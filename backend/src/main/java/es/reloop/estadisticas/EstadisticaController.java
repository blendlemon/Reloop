package es.reloop.estadisticas;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Estadísticas de ventas y compras: solo para el administrador. */
@RestController
@RequestMapping("/api/estadisticas")
@PreAuthorize("hasRole('ADMIN')")
public class EstadisticaController {

    private final EstadisticaService servicio;

    public EstadisticaController(EstadisticaService servicio) {
        this.servicio = servicio;
    }

    // GET /api/estadisticas?desde=2026-11-01&hasta=2026-11-30[&agrupar=DIA|MES]
    // Sin «agrupar», por día hasta 62 días y por mes a partir de ahí
    @GetMapping
    public EstadisticasDto calcular(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Agrupacion agrupar) {
        return servicio.calcular(desde, hasta, agrupar);
    }
}
