package es.reloop.compras;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

// Regla C1: un vendedor y al menos un artículo
public record NuevaCompraRequest(
        @NotNull @Valid VendedorRequest vendedor,
        @NotEmpty List<@Valid ArticuloRequest> articulos) {
}
