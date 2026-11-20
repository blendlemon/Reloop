package es.reloop.libro;

import es.reloop.compras.TipoDocumento;
import es.reloop.inventario.Articulo;
import java.math.BigDecimal;
import java.time.LocalDateTime;

// Contenido de la regla L2. Sirve para la consulta y para la exportación CSV
public record EntradaLibroDto(
        Long numero,
        LocalDateTime fechaHora,
        Long articuloId,
        String categoria,
        String descripcion,
        String marca,
        String modelo,
        String numeroSerie,
        String rasgos,
        BigDecimal precioPagado,
        Long vendedorId,
        String vendedor,
        TipoDocumento tipoDocumento,
        String numeroDocumento,
        String domicilio,
        boolean anulada,
        String observaciones) {

    public static EntradaLibroDto desde(EntradaLibro e) {
        Articulo a = e.getArticulo();
        // El vendedor, tal como era al hacer la compra (copia guardada en la entrada), no el actual
        return new EntradaLibroDto(e.getNumero(), e.getFechaHora(), a.getId(), a.getCategoria(),
                a.getDescripcion(), a.getMarca(), a.getModelo(), a.getNumeroSerie(), a.getRasgos(),
                a.getPrecioCompra(), a.getCompra().getVendedor().getId(),
                e.getVendedorNombre() + " " + e.getVendedorApellidos(), e.getVendedorTipoDocumento(),
                e.getVendedorNumeroDocumento(), e.getVendedorDomicilio(), e.isAnulada(), e.getObservaciones());
    }
}
