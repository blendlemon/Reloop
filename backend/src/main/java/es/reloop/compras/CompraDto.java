package es.reloop.compras;

import es.reloop.inventario.ArticuloDto;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Se construye dentro de un método @Transactional: lee vendedor, usuario y artículos (perezosos)
public record CompraDto(
        Long id,
        LocalDateTime fechaHora,
        VendedorDto vendedor,
        String usuario,
        BigDecimal total,
        EstadoCompra estado,
        String motivoAnulacion,
        List<ArticuloDto> articulos) {

    public static CompraDto desde(Compra c) {
        return new CompraDto(c.getId(), c.getFechaHora(), VendedorDto.desde(c.getVendedor()),
                c.getUsuario().getNombre(), c.getTotal(), c.getEstado(), c.getMotivoAnulacion(),
                c.getArticulos().stream().map(ArticuloDto::desde).toList());
    }
}
