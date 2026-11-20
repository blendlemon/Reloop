package es.reloop.compras;

import es.reloop.comun.Cambios;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.seguridad.Usuario;
import jakarta.persistence.criteria.Expression;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vendedores: consulta (todos los roles) y cambio de sus datos (administrador). */
@Service
public class VendedorService {

    private final VendedorRepository vendedores;
    private final CompraRepository compras;
    private final CambioVendedorRepository cambios;
    private final ArticuloRepository articulos;
    private final MovimientoRepository movimientos;

    public VendedorService(VendedorRepository vendedores, CompraRepository compras, CambioVendedorRepository cambios,
            ArticuloRepository articulos, MovimientoRepository movimientos) {
        this.vendedores = vendedores;
        this.compras = compras;
        this.cambios = cambios;
        this.articulos = articulos;
        this.movimientos = movimientos;
    }

    /** Lista por nombre; el texto se busca en nombre, apellidos y documento, sin tildes ni mayúsculas. */
    @Transactional(readOnly = true)
    public Pagina<VendedorResumenDto> listar(String texto, int pagina) {
        Specification<Vendedor> spec = (root, query, cb) -> {
            if (texto == null || texto.isBlank()) {
                return cb.conjunction();
            }
            // reloop_normalizar (migración V2): minúsculas y sin tildes, igual en los dos lados
            Expression<String> enVendedor = cb.function("reloop_normalizar", String.class,
                    cb.concat(cb.concat(cb.concat(cb.concat(root.get("nombre"), " "), root.get("apellidos")), " "),
                            root.<String>get("numeroDocumento")));
            Expression<String> buscado = cb.function("reloop_normalizar", String.class, cb.literal(texto.strip()));
            return cb.like(enVendedor, cb.concat(cb.concat("%", buscado), "%"));
        };
        var resultado = vendedores.findAll(spec, PageRequest.of(pagina, 20, Sort.by("nombre", "apellidos")));
        return Pagina.desde(resultado.map(v -> new VendedorResumenDto(VendedorDto.desde(v),
                compras.countByVendedorId(v.getId()))));
    }

    /** Ficha: datos, compras (la más reciente primero) e historial de cambios. */
    @Transactional(readOnly = true)
    public VendedorDetalleDto detalle(Long id) {
        Vendedor v = cargar(id);
        return new VendedorDetalleDto(VendedorDto.desde(v),
                compras.findByVendedorIdOrderByFechaHoraDesc(id).stream().map(CompraDto::desde).toList(),
                cambios.findByVendedorIdOrderByFechaHoraDesc(id).stream().map(CambioVendedorDto::desde).toList());
    }

    /**
     * Cambia los datos del vendedor (solo administrador, con motivo). Siempre queda en su historial.
     * <ul>
     * <li>ACTUALIZACION (se ha mudado, teléfono nuevo…): el libro no se toca. Cada entrada guarda los
     *     datos de cuando se hizo la compra; las compras nuevas llevarán los nuevos.</li>
     * <li>CORRECCION (se tomó mal un dato): si el dato figura en el libro, sus entradas pasan a mostrar
     *     el correcto, con una anotación (L3), y cada artículo lo anota en su historial.</li>
     * </ul>
     */
    @Transactional
    public VendedorDto cambiar(Long id, CambioVendedorRequest req, Usuario usuario) {
        Vendedor vendedor = cargar(id);
        String documento = req.numeroDocumento().strip();
        vendedores.findByNumeroDocumento(documento)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw new ReglaNegocioException("Ya hay otro vendedor con el documento " + documento);
                });

        DatosVendedor anteriores = DatosVendedor.desde(vendedor); // en una corrección, los erróneos
        Cambios cambiosHechos = vendedor.cambiarDatos(req.nombre(), req.apellidos(), req.tipoDocumento(), documento,
                req.domicilio(), req.telefono());
        if (cambiosHechos.vacio()) {
            throw new ReglaNegocioException("No hay ningún dato distinto que cambiar");
        }
        String motivo = req.motivo().strip();
        cambios.save(new CambioVendedor(vendedor, usuario, req.tipo(),
                Cambios.recortar("%s · Motivo: %s".formatted(cambiosHechos, motivo), 500)));

        if (req.tipo() == TipoCambioVendedor.CORRECCION && cambiosHechos.incluyeAlguno(Vendedor.CAMPOS_DEL_LIBRO)) {
            for (Articulo articulo : articulos.findByCompraVendedorId(id)) {
                if (articulo.getEntradaLibro() == null) {
                    continue;
                }
                // Cada entrada corrige solo lo que tenía mal (una compra anterior a una mudanza conserva su domicilio)
                Cambios enEntrada = articulo.getEntradaLibro().corregirVendedor(anteriores, vendedor);
                if (!enEntrada.vacio()) {
                    String anotacion = Cambios.recortar("Vendedor · %s · Motivo: %s".formatted(enEntrada, motivo), 500);
                    articulo.getEntradaLibro().anotar("Corrección: " + anotacion);
                    movimientos.save(new Movimiento(articulo, TipoMovimiento.CORRECCION, usuario, anotacion));
                }
            }
        }
        return VendedorDto.desde(vendedor);
    }

    private Vendedor cargar(Long id) {
        return vendedores.findById(id).orElseThrow(() -> new NoEncontradoException("Vendedor " + id));
    }
}
