package es.reloop.seguridad;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Comprueba en cada petición que la sesión del token sigue viva, además de la firma y la caducidad.
 * El token deja de valer al instante si su usuario ya no existe, está desactivado o su versión de
 * sesión ha cambiado (desactivación o cambio de contraseña). Spring Security responde entonces 401
 * y la web vuelve al login.
 */
@Component
public class ValidadorSesion implements OAuth2TokenValidator<Jwt> {

    /** Claim del token con la versión de sesión del usuario al iniciar sesión. */
    public static final String CLAIM_VERSION = "sv";

    private static final OAuth2Error SESION_CERRADA = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN,
            "La sesión ya no es válida: vuelve a iniciar sesión", null);

    private final UsuarioRepository usuarios;

    public ValidadorSesion(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Object claim = jwt.getClaims().get(CLAIM_VERSION);
        int versionDelToken = claim instanceof Number n ? n.intValue() : 0; // tokens antiguos, sin «sv»
        boolean vale = usuarios.findByEmail(jwt.getSubject())
                .filter(Usuario::isActivo)
                .filter(u -> u.getVersionSesion() == versionDelToken)
                .isPresent();
        return vale ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(SESION_CERRADA);
    }
}
