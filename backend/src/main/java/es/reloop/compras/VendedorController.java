package es.reloop.compras;

import es.reloop.seguridad.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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

    private final CompraService servicio;
    private final UsuarioActual usuarioActual;

    public VendedorController(CompraService servicio, UsuarioActual usuarioActual) {
        this.servicio = servicio;
        this.usuarioActual = usuarioActual;
    }

    /** GET /api/vendedores?documento=12345678Z → 200 con el vendedor, o 404 si no existe. */
    @GetMapping
    public VendedorDto buscar(@RequestParam @NotBlank String documento) {
        return servicio.buscarVendedor(documento);
    }

    /** Regla I2: corregir los datos del vendedor con motivo (queda en el libro y en el historial). */
    @PatchMapping("/{id}/correccion")
    @PreAuthorize("hasRole('ADMIN')")
    public VendedorDto corregir(@PathVariable Long id, @Valid @RequestBody CorreccionVendedorRequest req,
                                @AuthenticationPrincipal Jwt jwt) {
        return servicio.corregirVendedor(id, req, usuarioActual.de(jwt));
    }
}
