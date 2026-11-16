package es.reloop.comun;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Anulación de compra (C5) y de venta (D2): el motivo es obligatorio
public record MotivoRequest(
        @NotBlank @Size(max = 255) String motivo) {
}
