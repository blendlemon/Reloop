package es.reloop.estadisticas;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Estadísticas de ventas y compras para el administrador. Son consultas de agregación (sumas por
 * día o por mes), así que se hacen en SQL con JdbcTemplate: con JPA habría que cargar cada venta.
 */
@Service
public class EstadisticaService {

    /** Hasta este número de días se agrupa por día; con más, por mes (la gráfica sigue legible). */
    static final int DIAS_MAXIMOS_POR_DIA = 62;
    static final int DIAS_MAXIMOS = 3 * 366;

    private final JdbcTemplate jdbc;

    public EstadisticaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public EstadisticasDto calcular(LocalDate desde, LocalDate hasta, Agrupacion agrupar) {
        if (desde.isAfter(hasta)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha «desde» es posterior a «hasta»");
        }
        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        if (dias > DIAS_MAXIMOS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rango no puede pasar de 3 años");
        }
        Agrupacion agrupacion = agrupar != null ? agrupar
                : (dias <= DIAS_MAXIMOS_POR_DIA ? Agrupacion.DIA : Agrupacion.MES);
        String unidad = agrupacion.unidadPostgres();
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay(); // fin exclusivo: incluye todo el día «hasta»

        // Todos los periodos del rango, también los que no tienen movimientos (la gráfica no tiene huecos)
        Map<LocalDate, Acumulado> periodos = new TreeMap<>();
        for (LocalDate p = inicioDe(desde, agrupacion); !p.isAfter(hasta); p = siguiente(p, agrupacion)) {
            periodos.put(p, new Acumulado());
        }
        BigDecimal[] devolucionesPorMetodo = { BigDecimal.ZERO, BigDecimal.ZERO }; // efectivo, tarjeta

        // Ventas completadas por periodo y método de pago (las anuladas no cuentan)
        jdbc.query("""
                SELECT date_trunc(?, fecha_hora)::date AS periodo, metodo_pago, count(*) AS n, sum(total) AS importe
                FROM venta
                WHERE estado = 'COMPLETADA' AND fecha_hora >= ? AND fecha_hora < ?
                GROUP BY 1, 2
                """, rs -> {
            Acumulado a = periodos.get(rs.getObject("periodo", LocalDate.class));
            if ("TARJETA".equals(rs.getString("metodo_pago"))) {
                a.ventasTarjeta = rs.getBigDecimal("importe");
                a.numVentasTarjeta = rs.getInt("n");
            } else {
                a.ventasEfectivo = rs.getBigDecimal("importe");
                a.numVentasEfectivo = rs.getInt("n");
            }
        }, unidad, inicio, fin);

        // Compras registradas por periodo (las anuladas no cuentan)
        jdbc.query("""
                SELECT date_trunc(?, fecha_hora)::date AS periodo, count(*) AS n, sum(total) AS importe
                FROM compra
                WHERE estado = 'REGISTRADA' AND fecha_hora >= ? AND fecha_hora < ?
                GROUP BY 1
                """, rs -> {
            Acumulado a = periodos.get(rs.getObject("periodo", LocalDate.class));
            a.compras = rs.getBigDecimal("importe");
            a.numCompras = rs.getInt("n");
        }, unidad, inicio, fin);

        // Devoluciones por la fecha en que se hicieron, con el método de pago de su venta
        jdbc.query("""
                SELECT date_trunc(?, d.fecha_hora)::date AS periodo, v.metodo_pago, sum(d.importe) AS importe
                FROM devolucion d
                JOIN linea_venta l ON l.id = d.linea_venta_id
                JOIN venta v ON v.id = l.venta_id
                WHERE d.fecha_hora >= ? AND d.fecha_hora < ?
                GROUP BY 1, 2
                """, rs -> {
            BigDecimal importe = rs.getBigDecimal("importe");
            Acumulado a = periodos.get(rs.getObject("periodo", LocalDate.class));
            a.devoluciones = a.devoluciones.add(importe);
            int i = "TARJETA".equals(rs.getString("metodo_pago")) ? 1 : 0;
            devolucionesPorMetodo[i] = devolucionesPorMetodo[i].add(importe);
        }, unidad, inicio, fin);

        List<PeriodoDto> lista = new ArrayList<>();
        periodos.forEach((p, a) -> lista.add(new PeriodoDto(p, a.ventasEfectivo, a.ventasTarjeta,
                a.numVentasEfectivo, a.numVentasTarjeta, a.compras, a.numCompras, a.devoluciones)));
        return new EstadisticasDto(desde, hasta, agrupacion, lista, totales(lista, devolucionesPorMetodo));
    }

    private static TotalesDto totales(List<PeriodoDto> periodos, BigDecimal[] devolucionesPorMetodo) {
        BigDecimal efectivo = sumar(periodos.stream().map(PeriodoDto::ventasEfectivo).toList());
        BigDecimal tarjeta = sumar(periodos.stream().map(PeriodoDto::ventasTarjeta).toList());
        int numEfectivo = periodos.stream().mapToInt(PeriodoDto::numVentasEfectivo).sum();
        int numTarjeta = periodos.stream().mapToInt(PeriodoDto::numVentasTarjeta).sum();
        BigDecimal ventas = efectivo.add(tarjeta);
        int numVentas = numEfectivo + numTarjeta;
        BigDecimal ticketMedio = numVentas == 0 ? BigDecimal.ZERO
                : ventas.divide(BigDecimal.valueOf(numVentas), 2, RoundingMode.HALF_UP);
        return new TotalesDto(ventas, efectivo, tarjeta, numVentas, numEfectivo, numTarjeta, ticketMedio,
                sumar(periodos.stream().map(PeriodoDto::compras).toList()),
                periodos.stream().mapToInt(PeriodoDto::numCompras).sum(),
                devolucionesPorMetodo[0].add(devolucionesPorMetodo[1]),
                devolucionesPorMetodo[0], devolucionesPorMetodo[1]);
    }

    private static BigDecimal sumar(List<BigDecimal> importes) {
        return importes.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static LocalDate inicioDe(LocalDate dia, Agrupacion agrupacion) {
        return agrupacion == Agrupacion.MES ? dia.withDayOfMonth(1) : dia;
    }

    private static LocalDate siguiente(LocalDate periodo, Agrupacion agrupacion) {
        return agrupacion == Agrupacion.MES ? periodo.plusMonths(1) : periodo.plusDays(1);
    }

    /** Importes de un periodo mientras se leen las consultas */
    private static class Acumulado {
        BigDecimal ventasEfectivo = BigDecimal.ZERO;
        BigDecimal ventasTarjeta = BigDecimal.ZERO;
        int numVentasEfectivo;
        int numVentasTarjeta;
        BigDecimal compras = BigDecimal.ZERO;
        int numCompras;
        BigDecimal devoluciones = BigDecimal.ZERO;
    }
}
