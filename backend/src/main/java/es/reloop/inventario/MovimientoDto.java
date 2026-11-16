package es.reloop.inventario;

import java.time.LocalDateTime;

public record MovimientoDto(
        Long id,
        TipoMovimiento tipo,
        LocalDateTime fechaHora,
        String usuario,
        String detalle) {

    public static MovimientoDto desde(Movimiento m) {
        return new MovimientoDto(m.getId(), m.getTipo(), m.getFechaHora(),
                m.getUsuario().getNombre(), m.getDetalle());
    }
}
