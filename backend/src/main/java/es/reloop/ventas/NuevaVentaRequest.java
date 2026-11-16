package es.reloop.ventas;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// Regla V1: al menos una línea (los repetidos se rechazan en el servicio)
public record NuevaVentaRequest(
        @NotNull MetodoPago metodoPago,
        @NotEmpty List<@Valid LineaVentaRequest> lineas) {
}
