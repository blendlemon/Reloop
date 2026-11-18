package es.reloop.inventario;

import es.reloop.compras.VendedorDto;
import java.util.List;

// GET /api/articulos/{id}: ficha del artículo con su vendedor (dato del libro) y su historial
public record ArticuloDetalleDto(ArticuloDto articulo, VendedorDto vendedor, List<MovimientoDto> historial) {

    public static ArticuloDetalleDto desde(Articulo articulo, List<Movimiento> movimientos) {
        return new ArticuloDetalleDto(ArticuloDto.desde(articulo),
                VendedorDto.desde(articulo.getCompra().getVendedor()),
                movimientos.stream().map(MovimientoDto::desde).toList());
    }
}
