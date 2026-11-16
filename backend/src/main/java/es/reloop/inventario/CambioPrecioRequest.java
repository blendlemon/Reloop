package es.reloop.inventario;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

// PATCH /api/articulos/{id}/precio (regla I1)
public record CambioPrecioRequest(
        @NotNull @PositiveOrZero BigDecimal precioVenta) {
}
