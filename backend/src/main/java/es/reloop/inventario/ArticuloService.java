package es.reloop.inventario;

import es.reloop.comun.Cambios;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.seguridad.Usuario;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class ArticuloService {

    private final ArticuloRepository articulos;
    private final MovimientoRepository movimientos;

    public ArticuloService(ArticuloRepository articulos, MovimientoRepository movimientos) {
        this.articulos = articulos;
        this.movimientos = movimientos;
    }

    /**
     * Parecido mínimo (de 0 a 1) para aceptar un artículo con erratas: «playstacion» → «PlayStation».
     * Medido con los datos de la demo: 0,55 acepta «bicileta» (0,58) y deja fuera «casco» → «G-Shock» (0,50).
     */
    static final float PARECIDO_MINIMO = 0.55f;

    /**
     * Inventario con filtros. El texto se busca en descripción, categoría, marca, modelo y número de serie,
     * sin distinguir mayúsculas ni tildes (unaccent) y tolerando erratas (pg_trgm); las funciones
     * reloop_normalizar y reloop_texto_articulo están en la migración V2. Con texto, los resultados
     * salen por parecido; sin texto, por fecha de alta, los más recientes primero.
     */
    @Transactional(readOnly = true)
    public Pagina<ArticuloDto> buscar(EstadoArticulo estado, String texto, int pagina) {
        boolean conTexto = texto != null && !texto.isBlank();
        Specification<Articulo> spec = (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            if (conTexto) {
                Expression<String> buscado = cb.function("reloop_normalizar", String.class, cb.literal(texto.strip()));
                Expression<String> enArticulo = cb.function("reloop_texto_articulo", String.class,
                        root.get("descripcion"), root.get("categoria"), root.get("marca"),
                        root.get("modelo"), root.get("numeroSerie"));
                // word_similarity: cuánto se parece lo buscado al trozo más parecido del texto del artículo
                Expression<Float> parecido = cb.function("word_similarity", Float.class, buscado, enArticulo);

                condiciones.add(cb.or(
                        cb.like(enArticulo, cb.concat(cb.concat("%", buscado), "%")), // lo contiene tal cual
                        cb.ge(parecido, PARECIDO_MINIMO)));                           // o se le parece (erratas)

                // Más parecidos primero. La consulta de conteo (Long) no lleva orden
                if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                    query.orderBy(cb.desc(parecido), cb.desc(root.get("fechaAlta")));
                }
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        // Con texto, el orden lo pone la propia consulta (por parecido); sin texto, por fecha de alta
        PageRequest pedido = conTexto
                ? PageRequest.of(pagina, 20)
                : PageRequest.of(pagina, 20, Sort.by("fechaAlta").descending());
        Page<Articulo> resultado = articulos.findAll(spec, pedido);
        return Pagina.desde(resultado.map(ArticuloDto::desde));
    }

    /** GET /api/articulos/{id}: ficha con su historial, del movimiento más antiguo al más reciente. */
    @Transactional(readOnly = true)
    public ArticuloDetalleDto detalle(Long id) {
        Articulo articulo = cargar(id);
        return ArticuloDetalleDto.desde(articulo, movimientos.findByArticuloIdOrderByFechaHoraAsc(id));
    }

    /** Regla I1: solo EN_TIENDA; el historial guarda el precio anterior y el nuevo. */
    @Transactional
    public ArticuloDto cambiarPrecio(Long id, BigDecimal nuevo, Usuario usuario) {
        Articulo articulo = cargar(id);
        BigDecimal anterior = articulo.cambiarPrecio(nuevo); // 409 si no está EN_TIENDA
        movimientos.save(new Movimiento(articulo, TipoMovimiento.CAMBIO_PRECIO, usuario,
                "Precio de venta %s € → %s €".formatted(anterior.setScale(2, RoundingMode.HALF_UP), nuevo.setScale(2, RoundingMode.HALF_UP))));
        return ArticuloDto.desde(articulo);
    }

    /** Regla I3 (solo administrador): de EN_TIENDA a RETIRADO con un motivo de la lista. */
    @Transactional
    public ArticuloDto retirar(Long id, MotivoRetirada motivo, String detalle, Usuario usuario) {
        Articulo articulo = cargar(id);
        articulo.retirar(); // 409 si no está EN_TIENDA
        String texto = (detalle == null || detalle.isBlank()) ? motivo.name() : motivo + " · " + detalle;
        movimientos.save(new Movimiento(articulo, TipoMovimiento.RETIRADA, usuario, texto));
        return ArticuloDto.desde(articulo);
    }

    /** Regla I3 (solo administrador): de RETIRADO a EN_TIENDA con motivo. */
    @Transactional
    public ArticuloDto reactivar(Long id, String detalle, Usuario usuario) {
        Articulo articulo = cargar(id);
        articulo.reactivar(); // 409 si no está RETIRADO
        movimientos.save(new Movimiento(articulo, TipoMovimiento.REACTIVACION, usuario, detalle));
        return ArticuloDto.desde(articulo);
    }

    /**
     * Regla I2 (solo administrador): corrige los datos descriptivos con motivo. Deja rastro en el
     * historial (movimiento CORRECCION) y en el libro, cuya entrada no se edita: se anota (L3).
     */
    @Transactional
    public ArticuloDto corregir(Long id, CorreccionArticuloRequest req, Usuario usuario) {
        Articulo articulo = cargar(id);
        Cambios cambios = articulo.corregir(req.descripcion(), req.categoria(), req.marca(), req.modelo(),
                req.numeroSerie(), req.rasgos(), req.conservacion()); // 409 si está ANULADO
        if (cambios.vacio()) {
            throw new ReglaNegocioException("No hay ningún dato distinto que corregir");
        }
        String texto = "%s · Motivo: %s".formatted(cambios, req.motivo().strip());
        movimientos.save(new Movimiento(articulo, TipoMovimiento.CORRECCION, usuario, Cambios.recortar(texto, 500)));
        if (articulo.getEntradaLibro() != null) {
            articulo.getEntradaLibro().anotar("Corrección: " + texto);
        }
        return ArticuloDto.desde(articulo);
    }

    private Articulo cargar(Long id) {
        return articulos.findById(id).orElseThrow(() -> new NoEncontradoException("Artículo " + id));
    }
}