package es.reloop.inventario;

import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.seguridad.Usuario;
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

    @Transactional(readOnly = true)
    public Pagina<ArticuloDto> buscar(EstadoArticulo estado, String texto, int pagina) {
        Specification<Articulo> spec = (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.toLowerCase() + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(root.get("descripcion")), patron),
                        cb.like(cb.lower(root.get("marca")), patron),
                        cb.like(cb.lower(root.get("modelo")), patron),
                        cb.like(cb.lower(root.get("numeroSerie")), patron)));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        Page<Articulo> resultado = articulos.findAll(spec,
                PageRequest.of(pagina, 20, Sort.by("fechaAlta").descending()));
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

    private Articulo cargar(Long id) {
        return articulos.findById(id).orElseThrow(() -> new NoEncontradoException("Artículo " + id));
    }
}