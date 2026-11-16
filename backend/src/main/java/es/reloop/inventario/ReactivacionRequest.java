package es.reloop.inventario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/articulos/{id}/reactivacion (regla I3): la reactivación exige motivo
public record ReactivacionRequest(
        @NotBlank @Size(max = 400) String detalle) {
}
