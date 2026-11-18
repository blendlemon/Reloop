package es.reloop.seguridad;

// Sin passwordHash: nunca sale de la API
public record UsuarioDto(Long id, String nombre, String email, Rol rol, boolean activo) {

    public static UsuarioDto desde(Usuario u) {
        return new UsuarioDto(u.getId(), u.getNombre(), u.getEmail(), u.getRol(), u.isActivo());
    }
}
