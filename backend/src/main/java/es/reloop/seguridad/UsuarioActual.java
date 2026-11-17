package es.reloop.seguridad;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class UsuarioActual {

    private final UsuarioRepository usuarios;

    public UsuarioActual(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /** Devuelve el usuario del token. Falla con 401 si se borró o desactivó después de iniciar sesión. */
    public Usuario de(Jwt jwt) {
        return usuarios.findByEmail(jwt.getSubject())       // el email se guardó como subject en el login
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Usuario no válido"));
    }
}