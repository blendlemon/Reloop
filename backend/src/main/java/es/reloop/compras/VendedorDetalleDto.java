package es.reloop.compras;

import java.util.List;

// GET /api/vendedores/{id}: el vendedor, sus compras (la más reciente primero) y su historial de cambios
public record VendedorDetalleDto(VendedorDto vendedor, List<CompraDto> compras, List<CambioVendedorDto> cambios) {
}
