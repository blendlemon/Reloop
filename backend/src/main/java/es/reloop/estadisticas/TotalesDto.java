package es.reloop.estadisticas;

import java.math.BigDecimal;

/** Sumas del periodo completo. Las ventas y compras anuladas no cuentan. */
public record TotalesDto(
        BigDecimal ventas,
        BigDecimal ventasEfectivo,
        BigDecimal ventasTarjeta,
        int numVentas,
        int numVentasEfectivo,
        int numVentasTarjeta,
        BigDecimal ticketMedio,
        BigDecimal compras,
        int numCompras,
        BigDecimal devoluciones,
        BigDecimal devolucionesEfectivo,
        BigDecimal devolucionesTarjeta) {
}
