package es.reloop.comun;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class Contador {
    private final JdbcTemplate jdbc;

    public Contador(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Llamar siempre dentro de un método @Transactional. */
    public long siguiente(String nombre) {
        return jdbc.queryForObject(
            "UPDATE contador SET valor = valor + 1 WHERE nombre = ? RETURNING valor",
            Long.class, nombre);
    }
}