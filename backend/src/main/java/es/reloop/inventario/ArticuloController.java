package es.reloop.inventario;

import es.reloop.comun.Pagina;
import es.reloop.seguridad.UsuarioActual;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articulos")
public class ArticuloController {

    private final ArticuloService servicio;
    private final UsuarioActual usuarioActual;

    public ArticuloController(ArticuloService servicio, UsuarioActual usuarioActual) {
        this.servicio = servicio;
        this.usuarioActual = usuarioActual;
    }

    // GET /api/articulos?estado=EN_TIENDA&texto=play&pagina=0  (los tres son opcionales)
    @GetMapping
    public Pagina<ArticuloDto> buscar(@RequestParam(required = false) EstadoArticulo estado,
                                      @RequestParam(required = false) String texto,
                                      @RequestParam(defaultValue = "0") int pagina) {
        return servicio.buscar(estado, texto, pagina);
    }

    @GetMapping("/{id}")
    public ArticuloDetalleDto detalle(@PathVariable Long id) {
        return servicio.detalle(id);
    }

    @PatchMapping("/{id}/precio")
    public ArticuloDto cambiarPrecio(@PathVariable Long id, @Valid @RequestBody CambioPrecioRequest req,
                                     @AuthenticationPrincipal Jwt jwt) {
        return servicio.cambiarPrecio(id, req.precioVenta(), usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/retirada")
    @PreAuthorize("hasRole('ADMIN')")
    public ArticuloDto retirar(@PathVariable Long id, @Valid @RequestBody RetiradaRequest req,
                               @AuthenticationPrincipal Jwt jwt) {
        return servicio.retirar(id, req.motivo(), req.detalle(), usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/reactivacion")
    @PreAuthorize("hasRole('ADMIN')")
    public ArticuloDto reactivar(@PathVariable Long id, @Valid @RequestBody ReactivacionRequest req,
                                 @AuthenticationPrincipal Jwt jwt) {
        return servicio.reactivar(id, req.detalle(), usuarioActual.de(jwt));
    }

    // Regla I2: corregir datos descriptivos con motivo (queda en el historial y en el libro)
    @PatchMapping("/{id}/correccion")
    @PreAuthorize("hasRole('ADMIN')")
    public ArticuloDto corregir(@PathVariable Long id, @Valid @RequestBody CorreccionArticuloRequest req,
                                @AuthenticationPrincipal Jwt jwt) {
        return servicio.corregir(id, req, usuarioActual.de(jwt));
    }
}
