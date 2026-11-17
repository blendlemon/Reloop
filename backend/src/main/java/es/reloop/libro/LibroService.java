package es.reloop.libro;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Consulta y exportación del libro registro de objetos usados (reglas L2 y L3: solo lectura). */
@Service
public class LibroService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String BOM = "﻿"; // para que Excel detecte UTF-8 y muestre bien las tildes
    private static final String FIN_DE_LINEA = "\r\n";
    private static final List<String> CABECERA = List.of(
            "Número", "Fecha y hora", "Categoría", "Descripción", "Marca", "Modelo", "Número de serie",
            "Rasgos", "Precio pagado", "Nombre y apellidos", "Tipo de documento", "Número de documento",
            "Domicilio", "Anulada", "Observaciones");

    private final EntradaLibroRepository libro;

    public LibroService(EntradaLibroRepository libro) {
        this.libro = libro;
    }

    /** Entradas cuyas fechas caen entre desde y hasta, ambos días completos incluidos, por número. */
    @Transactional(readOnly = true)
    public List<EntradaLibroDto> consultar(LocalDate desde, LocalDate hasta) {
        if (desde.isAfter(hasta)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha «desde» es posterior a «hasta»");
        }
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay().minusNanos(1); // hasta las 23:59:59.999… de «hasta»
        return libro.findByFechaHoraBetweenOrderByNumeroAsc(inicio, fin).stream()
                .map(EntradaLibroDto::desde)
                .toList();
    }

    /** CSV con BOM UTF-8, separador «;» y cada campo entre comillas. */
    @Transactional(readOnly = true)
    public byte[] exportarCsv(LocalDate desde, LocalDate hasta) {
        StringBuilder csv = new StringBuilder(BOM);
        csv.append(fila(CABECERA.stream()));
        for (EntradaLibroDto e : consultar(desde, hasta)) {
            csv.append(fila(Stream.of(
                    String.valueOf(e.numero()),
                    e.fechaHora().format(FECHA),
                    e.categoria(),
                    e.descripcion(),
                    e.marca(),
                    e.modelo(),
                    e.numeroSerie(),
                    e.rasgos(),
                    euros(e.precioPagado()),
                    e.vendedor(),
                    e.tipoDocumento().name(),
                    e.numeroDocumento(),
                    e.domicilio(),
                    e.anulada() ? "Sí" : "No",
                    e.observaciones())));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String fila(Stream<String> campos) {
        return campos.map(LibroService::campo).collect(Collectors.joining(";")) + FIN_DE_LINEA;
    }

    /** Entre comillas y con las comillas internas duplicadas: así un «;» o un salto de línea no rompen las columnas. */
    private static String campo(String valor) {
        return valor == null ? "\"\"" : "\"" + valor.replace("\"", "\"\"") + "\"";
    }

    /** Coma decimal (80,00) para que Excel en español lo lea como número. */
    private static String euros(BigDecimal importe) {
        return importe.setScale(2).toPlainString().replace('.', ',');
    }
}
