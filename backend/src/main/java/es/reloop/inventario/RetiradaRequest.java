package es.reloop.inventario;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// POST /api/articulos/{id}/retirada (regla I3): motivo de la lista y detalle opcional
public record RetiradaRequest(
        @NotNull MotivoRetirada motivo,
        @Size(max = 400) String detalle) {
}
