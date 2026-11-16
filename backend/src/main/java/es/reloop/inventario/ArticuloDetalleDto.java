package es.reloop.inventario;

import java.util.List;

// GET /api/articulos/{id}: ficha del artículo con su historial
public record ArticuloDetalleDto(ArticuloDto articulo, List<MovimientoDto> historial) {

    public static ArticuloDetalleDto desde(Articulo articulo, List<Movimiento> movimientos) {
        return new ArticuloDetalleDto(ArticuloDto.desde(articulo),
                movimientos.stream().map(MovimientoDto::desde).toList());
    }
}
