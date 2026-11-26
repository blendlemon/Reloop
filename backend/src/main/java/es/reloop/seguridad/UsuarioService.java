package es.reloop.seguridad;

import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.ReglaNegocioException;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestión de usuarios de la tienda: la hace su administrador, según los roles. */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
    }

    /** El email se guarda en minúsculas: así no hay dos cuentas que solo se distingan por mayúsculas. */
    public static String normalizarEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar() {
        return usuarios.findAllByOrderByNombreAsc().stream().map(UsuarioDto::desde).toList();
    }

    @Transactional
    public UsuarioDto crear(NuevoUsuarioRequest req) {
        String email = normalizarEmail(req.email());
        if (usuarios.findByEmail(email).isPresent()) {
            throw new ReglaNegocioException("Ya existe un usuario con el email " + email);
        }
        Usuario u = usuarios.save(new Usuario(req.nombre().strip(), email,
                passwordEncoder.encode(req.password()), req.rol())); // nunca la contraseña en claro
        return UsuarioDto.desde(u);
    }

    @Transactional
    public UsuarioDto desactivar(Long id, Usuario actual) {
        if (id.equals(actual.getId())) {
            // Evita que la tienda se quede sin nadie que pueda administrarla por un descuido
            throw new ReglaNegocioException("No puedes desactivar tu propio usuario");
        }
        Usuario u = cargar(id);
        u.desactivar(); // ya no entra y sus sesiones abiertas se cierran (versión de sesión, ValidadorSesion)
        return UsuarioDto.desde(u);
    }

    @Transactional
    public UsuarioDto reactivar(Long id) {
        Usuario u = cargar(id);
        u.reactivar();
        return UsuarioDto.desde(u);
    }

    @Transactional
    public void cambiarPassword(Long id, String password) {
        cargar(id).cambiarPassword(passwordEncoder.encode(password));
    }

    private Usuario cargar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new NoEncontradoException("Usuario " + id));
    }
}
