package es.reloop.inventario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// PATCH /api/articulos/{id}/correccion (regla I2, solo administrador).
// Llegan todos los datos descriptivos (los que no cambian, con su valor actual) y el motivo.
public record CorreccionArticuloRequest(
        @NotBlank @Size(max = 255) String descripcion,
        @NotBlank @Size(max = 50) String categoria,
        @Size(max = 100) String marca,
        @Size(max = 100) String modelo,
        @Size(max = 100) String numeroSerie,
        @Size(max = 255) String rasgos,
        @NotNull Conservacion conservacion,
        @NotBlank @Size(max = 200) String motivo) {
}
