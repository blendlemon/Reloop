package es.reloop.ventas;

import java.math.BigDecimal;

// devolucion es null si la línea no se ha devuelto
public record LineaVentaDto(
        Long id,
        Long articuloId,
        String descripcion,
        BigDecimal precio,
        DevolucionDto devolucion) {

    public static LineaVentaDto desde(LineaVenta l) {
        return new LineaVentaDto(l.getId(), l.getArticulo().getId(), l.getArticulo().getDescripcion(),
                l.getPrecio(), l.tieneDevolucion() ? DevolucionDto.desde(l.getDevolucion()) : null);
    }
}
