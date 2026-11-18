package es.reloop.seguridad;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Usuarios de la tienda: todo solo para el administrador. */
@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService servicio;
    private final UsuarioActual usuarioActual;

    public UsuarioController(UsuarioService servicio, UsuarioActual usuarioActual) {
        this.servicio = servicio;
        this.usuarioActual = usuarioActual;
    }

    @GetMapping
    public List<UsuarioDto> listar() {
        return servicio.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto crear(@Valid @RequestBody NuevoUsuarioRequest req) {
        return servicio.crear(req);
    }

    @PostMapping("/{id}/desactivacion")
    public UsuarioDto desactivar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return servicio.desactivar(id, usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/reactivacion")
    public UsuarioDto reactivar(@PathVariable Long id) {
        return servicio.reactivar(id);
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarPassword(@PathVariable Long id, @Valid @RequestBody PasswordRequest req) {
        servicio.cambiarPassword(id, req.password());
    }
}
