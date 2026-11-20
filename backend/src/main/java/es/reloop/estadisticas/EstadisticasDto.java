package es.reloop.estadisticas;

import java.time.LocalDate;
import java.util.List;

// GET /api/estadisticas: un periodo por día o por mes, sin huecos, y las sumas del rango
public record EstadisticasDto(
        LocalDate desde,
        LocalDate hasta,
        Agrupacion agrupacion,
        List<PeriodoDto> periodos,
        TotalesDto totales) {
}
