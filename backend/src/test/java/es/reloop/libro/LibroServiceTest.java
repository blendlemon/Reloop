package es.reloop.libro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.CompraDto;
import es.reloop.compras.CompraService;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.inventario.Conservacion;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Reglas L2 y L3: consulta por fechas y exportación CSV. Cada prueba se deshace al terminar. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class LibroServiceTest {

    private static final LocalDate HOY = LocalDate.now();

    @Autowired LibroService servicio;
    @Autowired CompraService compras;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

    Usuario usuario;
    String documento;
    CompraDto compra; // 2 artículos: una consola y un reloj con rasgos «difíciles» para el CSV

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(DatosPrueba.usuario());
        documento = DatosPrueba.unico();
        compra = compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Lucía", "Pérez Varela", TipoDocumento.DNI, documento,
                        "Rúa Real 12, Pontevedra", null),
                List.of(new ArticuloRequest("PlayStation 4 Slim", "Consolas", "Sony", "CUH-2216A", "MB123",
                                "Rayada en la tapa", Conservacion.BUENO, new BigDecimal("80"), new BigDecimal("140")),
                        new ArticuloRequest("Reloj Casio", "Relojes", "Casio", null, null,
                                "Golpe en la \"esfera\"; funciona", Conservacion.ACEPTABLE,
                                new BigDecimal("25.5"), new BigDecimal("55")))),
                usuario);
        em.flush();
        em.clear();
    }

    /** Solo las entradas de la compra de esta prueba (la base de datos de pruebas puede tener otras). */
    private List<EntradaLibroDto> deEstaCompra(List<EntradaLibroDto> entradas) {
        return entradas.stream().filter(e -> e.numeroDocumento().equals(documento)).toList();
    }

    @Test
    void consultaConTodosLosCamposDeL2() {
        List<EntradaLibroDto> entradas = deEstaCompra(servicio.consultar(HOY, HOY));

        assertThat(entradas).hasSize(2);
        assertThat(entradas.get(1).numero()).isEqualTo(entradas.get(0).numero() + 1);
        EntradaLibroDto consola = entradas.get(0);
        assertThat(consola.descripcion()).isEqualTo("PlayStation 4 Slim");
        assertThat(consola.categoria()).isEqualTo("Consolas");
        assertThat(consola.marca()).isEqualTo("Sony");
        assertThat(consola.modelo()).isEqualTo("CUH-2216A");
        assertThat(consola.numeroSerie()).isEqualTo("MB123");
        assertThat(consola.rasgos()).isEqualTo("Rayada en la tapa");
        assertThat(consola.precioPagado()).isEqualByComparingTo("80");
        assertThat(consola.vendedor()).isEqualTo("Lucía Pérez Varela");
        assertThat(consola.tipoDocumento()).isEqualTo(TipoDocumento.DNI);
        assertThat(consola.domicilio()).isEqualTo("Rúa Real 12, Pontevedra");
        assertThat(consola.anulada()).isFalse();
    }

    @Test
    void filtraPorDiasCompletos() {
        // Movemos la primera entrada 10 días atrás
        Long numero = deEstaCompra(servicio.consultar(HOY, HOY)).get(0).numero();
        jdbc.update("UPDATE entrada_libro SET fecha_hora = fecha_hora - INTERVAL '10 days' WHERE numero = ?", numero);

        assertThat(deEstaCompra(servicio.consultar(HOY, HOY))).hasSize(1);
        assertThat(deEstaCompra(servicio.consultar(HOY.minusDays(10), HOY.minusDays(10))))
                .extracting(EntradaLibroDto::numero).containsExactly(numero);
        assertThat(deEstaCompra(servicio.consultar(HOY.minusDays(30), HOY))).hasSize(2);
        assertThat(deEstaCompra(servicio.consultar(HOY.plusDays(1), HOY.plusDays(5)))).isEmpty();
    }

    @Test
    void incluyeLasObservacionesDeUnaAnulacion() { // L3: no se borra, se anota
        compras.anular(compra.id(), "Vendedor menor de edad", usuario);
        em.flush();
        em.clear();

        assertThat(deEstaCompra(servicio.consultar(HOY, HOY))).hasSize(2).allSatisfy(e -> {
            assertThat(e.anulada()).isTrue();
            assertThat(e.observaciones()).contains("Vendedor menor de edad");
        });
    }

    @Test
    void desdePosteriorAHastaDa400() {
        assertThatThrownBy(() -> servicio.consultar(HOY, HOY.minusDays(1)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
    }

    @Test
    void csvConBomCabeceraTildesYCamposEscapados() {
        compras.anular(compra.id(), "Error; repetida", usuario);
        em.flush();
        em.clear();

        String csv = new String(servicio.exportarCsv(HOY, HOY), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("﻿");
        List<String> lineas = csv.substring(1).lines().toList();
        assertThat(lineas.get(0)).isEqualTo(
                "\"Número\";\"Fecha y hora\";\"Categoría\";\"Descripción\";\"Marca\";\"Modelo\";"
                        + "\"Número de serie\";\"Rasgos\";\"Precio pagado\";\"Nombre y apellidos\";"
                        + "\"Tipo de documento\";\"Número de documento\";\"Domicilio\";\"Anulada\";\"Observaciones\"");
        assertThat(csv).contains("\r\n");

        String reloj = lineas.stream().filter(l -> l.contains("Reloj Casio")).findFirst().orElseThrow();
        assertThat(reloj)
                .contains("\"Golpe en la \"\"esfera\"\"; funciona\"") // comillas duplicadas y «;» dentro de comillas
                .contains("\"25,50\"")                               // coma decimal
                .contains("\"Lucía Pérez Varela\"")                  // tildes intactas
                .contains("\"Rúa Real 12, Pontevedra\"")
                .contains("\"Sí\"")
                .contains("\"Anulada: Error; repetida\"");
        // 15 columnas: contando solo los «;» que separan campos ("…";"…")
        assertThat(reloj.split("\";\"", -1)).hasSize(15);
    }
}
