package es.reloop.ventas;

import es.reloop.comun.Contador;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.seguridad.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.HashSet;
import java.util.Set;

@Service
public class VentaService {

    private final VentaRepository ventas;
    private final LineaVentaRepository lineas;
    private final DevolucionRepository devoluciones;
    private final ArticuloRepository articulos;
    private final MovimientoRepository movimientos;
    private final Contador contador;
    private final int plazoDias; // reloop.devoluciones.plazo-dias del application.yaml (30)

    public VentaService(VentaRepository ventas, LineaVentaRepository lineas, DevolucionRepository devoluciones,
                        ArticuloRepository articulos, MovimientoRepository movimientos, Contador contador,
                        @Value("${reloop.devoluciones.plazo-dias}") int plazoDias) {
        this.ventas = ventas;
        this.lineas = lineas;
        this.devoluciones = devoluciones;
        this.articulos = articulos;
        this.movimientos = movimientos;
        this.contador = contador;
        this.plazoDias = plazoDias;
    }

    @Transactional
    public VentaDto vender(NuevaVentaRequest req, Usuario usuario) {
        // 1. V1: el mismo artículo no puede ir dos veces en la venta
        Set<Long> ids = new HashSet<>();
        for (LineaVentaRequest l : req.lineas()) {
            if (!ids.add(l.articuloId())) {
                throw new ReglaNegocioException(
                        "El artículo %d está repetido en la venta".formatted(l.articuloId()));
            }
        }

        // 4. V4: número de ticket correlativo (si algo falla después, el incremento se deshace)
        String numeroTicket = "T%d-%06d".formatted(Year.now().getValue(), contador.siguiente("TICKET"));
        Venta venta = new Venta(numeroTicket, usuario, req.metodoPago());

        for (LineaVentaRequest l : req.lineas()) {
            // 2. Cargar el artículo; 404 si no existe
            Articulo articulo = articulos.findById(l.articuloId())
                    .orElseThrow(() -> new NoEncontradoException("Artículo " + l.articuloId()));

            // 3. V3: sin precio, se cobra el PVP; con precio, es un descuento
            BigDecimal precio = (l.precio() != null) ? l.precio() : articulo.getPrecioVenta();

            // V2: anadirLinea llama a articulo.vender(); si no está EN_TIENDA lanza
            // ReglaNegocioException y @Transactional deshace TODA la venta
            venta.anadirLinea(articulo, precio);
        }

        // 5. Guardar venta y líneas (cascada) y un movimiento VENTA por artículo
        ventas.save(venta);
        for (LineaVenta linea : venta.getLineas()) {
            Articulo a = linea.getArticulo();
            movimientos.save(new Movimiento(a, TipoMovimiento.VENTA, usuario,
                    "Ticket %s · precio %s € (PVP %s €)".formatted(
                            numeroTicket, linea.getPrecio().setScale(2, RoundingMode.HALF_UP),
                            a.getPrecioVenta().setScale(2, RoundingMode.HALF_UP))));
        }

        // 6. V5: si otro usuario vendió el mismo artículo a la vez, @Version lanza
        //    ObjectOptimisticLockingFailureException al confirmar y ManejadorErrores devuelve 409
        return VentaDto.desde(venta);
    }

    /** Regla D2 (solo administrador): mismo día y sin devoluciones. El número de ticket no se reutiliza. */
    @Transactional
    public VentaDto anular(Long id, String motivo, Usuario usuario) {
        Venta venta = cargar(id);
        // Comprueba la regla D2 y devuelve cada artículo a EN_TIENDA; si no se puede, 409
        venta.anular(motivo);

        for (LineaVenta linea : venta.getLineas()) {
            movimientos.save(new Movimiento(linea.getArticulo(), TipoMovimiento.ANULACION_VENTA, usuario,
                    "Venta %s anulada: %s".formatted(venta.getNumeroTicket(), motivo)));
        }
        return VentaDto.desde(venta);
    }

    /** Regla D1: por línea, dentro de plazo y una sola vez. El importe devuelto es el precio de la línea. */
    @Transactional
    public VentaDto devolver(Long ventaId, DevolucionRequest req, Usuario usuario) {
        Venta venta = cargar(ventaId);
        LineaVenta linea = lineas.findByIdAndVentaId(req.lineaId(), ventaId)
                .orElseThrow(() -> new NoEncontradoException(
                        "Línea %d de la venta %s".formatted(req.lineaId(), venta.getNumeroTicket())));

        if (venta.getFechaHora().plusDays(plazoDias).isBefore(LocalDateTime.now())) {
            throw new ReglaNegocioException("La venta %s tiene más de %d días: fuera del plazo de devolución"
                    .formatted(venta.getNumeroTicket(), plazoDias));
        }

        // El constructor comprueba que la venta esté COMPLETADA y la línea sin devolver,
        // y mueve el artículo a EN_TIENDA o RETIRADO según el destino
        Devolucion devolucion = devoluciones.save(new Devolucion(linea, usuario, req.motivo(), req.destino()));
        movimientos.save(new Movimiento(linea.getArticulo(), TipoMovimiento.DEVOLUCION, usuario,
                "Ticket %s · devuelto %s € · destino %s · %s".formatted(venta.getNumeroTicket(),
                        devolucion.getImporte(), req.destino(), req.motivo())));
        return VentaDto.desde(venta);
    }

    /** GET /api/ventas?pagina=0: de la más reciente a la más antigua, 20 por página. */
    @Transactional(readOnly = true)
    public Pagina<VentaDto> listar(int pagina) {
        return Pagina.desde(ventas
                .findAll(PageRequest.of(pagina, 20, Sort.by("fechaHora").descending()))
                .map(VentaDto::desde));
    }

    /** GET /api/ventas/{id}: la venta con sus líneas y devoluciones. */
    @Transactional(readOnly = true)
    public VentaDto detalle(Long id) {
        return VentaDto.desde(cargar(id));
    }

    private Venta cargar(Long id) {
        return ventas.findById(id).orElseThrow(() -> new NoEncontradoException("Venta " + id));
    }
}
