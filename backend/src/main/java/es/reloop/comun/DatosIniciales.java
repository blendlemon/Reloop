package es.reloop.comun;

import es.reloop.compras.CompraRepository;
import es.reloop.seguridad.Rol;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component // Spring lo crea y ejecuta run() al arrancar
public class DatosIniciales implements CommandLineRunner {

    private final UsuarioRepository usuarios;
    private final CompraRepository compras;
    private final PasswordEncoder passwordEncoder;
    private final DatosDemo datosDemo;

    @Value("${reloop.demo.datos:true}") // del application.yaml; en las pruebas vale false
    private boolean conDatosDemo;

    // Contraseña del primer administrador: en producción, la variable de entorno ADMIN_PASSWORD.
    // Ese administrador da de alta después al resto de usuarios desde la pantalla «Usuarios».
    @Value("${reloop.admin.password:admin123}")
    private String passwordAdmin;

    public DatosIniciales(UsuarioRepository usuarios, CompraRepository compras,
                          PasswordEncoder passwordEncoder, DatosDemo datosDemo) {
        this.usuarios = usuarios;
        this.compras = compras;
        this.passwordEncoder = passwordEncoder;
        this.datosDemo = datosDemo;
    }

    /** Una sola transacción: si algo falla, no queda una demo a medias. */
    @Override
    @Transactional
    public void run(String... args) {
        crearUsuarios();
        if (conDatosDemo && compras.count() == 0) { // solo en una base de datos sin compras
            datosDemo.crear(usuario("admin@reloop.es"), usuario("empleado@reloop.es"));
        }
    }

    private void crearUsuarios() {
        if (usuarios.count() > 0) {
            return; // ya existen: no duplicar en cada arranque
        }
        usuarios.save(new Usuario("Administración", "admin@reloop.es",
                passwordEncoder.encode(passwordAdmin), Rol.ADMIN));
        usuarios.save(new Usuario("Empleado", "empleado@reloop.es",
                passwordEncoder.encode("empleado123"), Rol.EMPLEADO));
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Falta el usuario " + email));
    }
}
