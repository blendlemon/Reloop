package es.reloop.ventas;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// POST /api/ventas/{id}/devoluciones (regla D1)
public record DevolucionRequest(
        @NotNull Long lineaId,
        @NotBlank @Size(max = 255) String motivo,
        @NotNull DestinoDevolucion destino) {
}
