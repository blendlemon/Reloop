package es.reloop.seguridad;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // Login y UsuarioActual: el email es el "subject" del JWT
    Optional<Usuario> findByEmail(String email);

    // Pantalla de usuarios: por nombre
    List<Usuario> findAllByOrderByNombreAsc();
}
