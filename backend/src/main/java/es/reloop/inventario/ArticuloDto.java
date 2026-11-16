package es.reloop.inventario;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Sin el campo version: es interno del bloqueo optimista
public record ArticuloDto(
        Long id,
        Long compraId,
        String descripcion,
        String categoria,
        String marca,
        String modelo,
        String numeroSerie,
        String rasgos,
        Conservacion conservacion,
        BigDecimal precioCompra,
        BigDecimal precioVenta,
        EstadoArticulo estado,
        LocalDateTime fechaAlta) {

    public static ArticuloDto desde(Articulo a) {
        return new ArticuloDto(a.getId(), a.getCompra().getId(), a.getDescripcion(), a.getCategoria(),
                a.getMarca(), a.getModelo(), a.getNumeroSerie(), a.getRasgos(), a.getConservacion(),
                a.getPrecioCompra(), a.getPrecioVenta(), a.getEstado(), a.getFechaAlta());
    }
}
