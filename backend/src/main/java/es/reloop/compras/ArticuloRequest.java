package es.reloop.compras;

import es.reloop.inventario.Conservacion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

// Los tamaños máximos coinciden con las columnas de la tabla articulo
public record ArticuloRequest(
        @NotBlank @Size(max = 255) String descripcion,
        @NotBlank @Size(max = 50) String categoria,
        @Size(max = 100) String marca,
        @Size(max = 100) String modelo,
        @Size(max = 100) String numeroSerie,
        @Size(max = 255) String rasgos,
        @NotNull Conservacion conservacion,
        @NotNull @PositiveOrZero BigDecimal precioCompra,
        @NotNull @PositiveOrZero BigDecimal precioVenta) {
}
