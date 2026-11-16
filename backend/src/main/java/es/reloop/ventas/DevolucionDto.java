package es.reloop.ventas;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DevolucionDto(
        Long id,
        LocalDateTime fechaHora,
        String usuario,
        String motivo,
        BigDecimal importe,
        DestinoDevolucion destino) {

    public static DevolucionDto desde(Devolucion d) {
        return new DevolucionDto(d.getId(), d.getFechaHora(), d.getUsuario().getNombre(),
                d.getMotivo(), d.getImporte(), d.getDestino());
    }
}
