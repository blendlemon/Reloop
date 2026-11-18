package es.reloop.compras;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// PATCH /api/vendedores/{id}/correccion (regla I2, solo administrador).
// Llegan todos los datos del vendedor (los que no cambian, con su valor actual) y el motivo.
public record CorreccionVendedorRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 150) String apellidos,
        @NotNull TipoDocumento tipoDocumento,
        @NotBlank @Size(max = 20) String numeroDocumento,
        @NotBlank @Size(max = 255) String domicilio,
        @Size(max = 20) String telefono,
        @NotBlank @Size(max = 200) String motivo) {
}
