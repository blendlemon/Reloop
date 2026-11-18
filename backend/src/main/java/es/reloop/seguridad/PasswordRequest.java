package es.reloop.seguridad;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// PUT /api/usuarios/{id}/password (solo administrador): contraseña nueva
public record PasswordRequest(@NotBlank @Size(min = 8, max = 72) String password) {
}
