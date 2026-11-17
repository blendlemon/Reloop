package es.reloop.compras;

import es.reloop.seguridad.UsuarioActual;
import es.reloop.comun.MotivoRequest;
import es.reloop.comun.Pagina;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private final CompraService servicio;
    private final UsuarioActual usuarioActual;

    public CompraController(CompraService servicio, UsuarioActual usuarioActual) {
        this.servicio = servicio;
        this.usuarioActual = usuarioActual;
    }

    @GetMapping
    public Pagina<CompraDto> listar(@RequestParam(defaultValue = "0") @PositiveOrZero int pagina) {
        return servicio.listar(pagina);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompraDto registrar(@Valid @RequestBody NuevaCompraRequest req,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.registrar(req, usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/anulacion")
    @PreAuthorize("hasRole('ADMIN')")
    public CompraDto anular(@PathVariable Long id, @Valid @RequestBody MotivoRequest req,
            @AuthenticationPrincipal Jwt jwt) {
        return servicio.anular(id, req.motivo(), usuarioActual.de(jwt));
    }
}
