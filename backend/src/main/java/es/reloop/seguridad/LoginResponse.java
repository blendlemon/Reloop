package es.reloop.seguridad;

public record LoginResponse(String token, String nombre, String rol) {
}
