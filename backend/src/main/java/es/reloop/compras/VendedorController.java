package es.reloop.compras;

import es.reloop.comun.Pagina;
import es.reloop.seguridad.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vendedores")
public class VendedorController {

    private final CompraService compras;
    private final VendedorService servicio;
    private final UsuarioActual usuarioActual;

    public VendedorController(CompraService compras, VendedorService servicio, UsuarioActual usuarioActual) {
        this.compras = compras;
        this.servicio = servicio;
        this.usuarioActual = usuarioActual;
    }

    /** GET /api/vendedores?documento=12345678Z → 200 con el vendedor, o 404 si no existe (Nueva compra). */
    @GetMapping
    public VendedorDto buscar(@RequestParam @NotBlank String documento) {
        return compras.buscarVendedor(documento);
    }

    /** GET /api/vendedores/lista?texto=lucia&pagina=0 → por nombre, apellidos o documento, sin tildes. */
    @GetMapping("/lista")
    public Pagina<VendedorResumenDto> listar(@RequestParam(required = false) String texto,
                                             @RequestParam(defaultValue = "0") @PositiveOrZero int pagina) {
        return servicio.listar(texto, pagina);
    }

    /** GET /api/vendedores/{id} → datos, compras e historial de cambios. */
    @GetMapping("/{id}")
    public VendedorDetalleDto detalle(@PathVariable Long id) {
        return servicio.detalle(id);
    }

    /** Cambio de datos (solo administrador): ACTUALIZACION (ha cambiado) o CORRECCION (se tomó mal). */
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public VendedorDto cambiar(@PathVariable Long id, @Valid @RequestBody CambioVendedorRequest req,
                               @AuthenticationPrincipal Jwt jwt) {
        return servicio.cambiar(id, req, usuarioActual.de(jwt));
    }
}
