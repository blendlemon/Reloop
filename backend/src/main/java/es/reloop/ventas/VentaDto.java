package es.reloop.ventas;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Se construye dentro de un método @Transactional: lee usuario y líneas (perezosos)
public record VentaDto(
        Long id,
        String numeroTicket,
        LocalDateTime fechaHora,
        String usuario,
        MetodoPago metodoPago,
        BigDecimal total,
        EstadoVenta estado,
        String motivoAnulacion,
        List<LineaVentaDto> lineas) {

    public static VentaDto desde(Venta v) {
        return new VentaDto(v.getId(), v.getNumeroTicket(), v.getFechaHora(), v.getUsuario().getNombre(),
                v.getMetodoPago(), v.getTotal(), v.getEstado(), v.getMotivoAnulacion(),
                v.getLineas().stream().map(LineaVentaDto::desde).toList());
    }
}
