package es.reloop.estadisticas;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un punto de la gráfica: el día (o el primer día del mes) y sus importes. */
public record PeriodoDto(
        LocalDate inicio,
        BigDecimal ventasEfectivo,
        BigDecimal ventasTarjeta,
        int numVentasEfectivo,
        int numVentasTarjeta,
        BigDecimal compras,
        int numCompras,
        BigDecimal devoluciones) {
}
