package es.reloop.compras;

import java.time.LocalDateTime;

public record CambioVendedorDto(Long id, LocalDateTime fechaHora, String usuario, TipoCambioVendedor tipo, String detalle) {

    public static CambioVendedorDto desde(CambioVendedor c) {
        return new CambioVendedorDto(c.getId(), c.getFechaHora(), c.getUsuario().getNombre(), c.getTipo(), c.getDetalle());
    }
}
