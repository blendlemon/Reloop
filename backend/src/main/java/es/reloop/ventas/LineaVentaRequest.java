package es.reloop.ventas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

// Regla V3: si precio viene vacío, se usa el precio de venta del artículo
public record LineaVentaRequest(
        @NotNull Long articuloId,
        @PositiveOrZero BigDecimal precio) {
}
