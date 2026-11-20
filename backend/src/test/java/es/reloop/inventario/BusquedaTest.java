package es.reloop.inventario;

import static org.assertj.core.api.Assertions.assertThat;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.CompraDto;
import es.reloop.compras.CompraService;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** Búsqueda del inventario sin tildes ni mayúsculas y con erratas (unaccent + pg_trgm, migración V2). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class BusquedaTest {

    @Autowired ArticuloService servicio;
    @Autowired CompraService compras;
    @Autowired UsuarioRepository usuarios;
    @Autowired EntityManager em;

    Set<Long> deEstaPrueba; // la base de datos de pruebas puede tener artículos de otras clases

    @BeforeEach
    void preparar() {
        CompraDto compra = compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Luis", "García", TipoDocumento.DNI, DatosPrueba.unico(), "C/ Mayor 1", null),
                List.of(articulo("PlayStation 4 Slim 500 GB", "Consolas", "Sony", "MB123456789"),
                        articulo("Mando DualShock 4", "Consolas", "Sony", null),
                        articulo("Cámara réflex EOS 600D", "Fotografía", "Canon", null),
                        articulo("Lámpara de pie", "Hogar", null, null),
                        articulo("Guitarra eléctrica Stratocaster", "Música", "Fender", null))),
                usuarios.save(DatosPrueba.usuario()));
        em.flush();
        em.clear();
        deEstaPrueba = compra.articulos().stream().map(ArticuloDto::id).collect(Collectors.toSet());
    }

    private static ArticuloRequest articulo(String descripcion, String categoria, String marca, String serie) {
        return new ArticuloRequest(descripcion, categoria, marca, null, serie, null, Conservacion.BUENO,
                new BigDecimal("10"), new BigDecimal("20"));
    }

    /** Descripciones encontradas, en el orden en que las devuelve la búsqueda */
    private List<String> buscar(EstadoArticulo estado, String texto) {
        return servicio.buscar(estado, texto, 0).contenido().stream()
                .filter(a -> deEstaPrueba.contains(a.id()))
                .map(ArticuloDto::descripcion)
                .toList();
    }

    private List<String> buscar(String texto) {
        return buscar(null, texto);
    }

    @Test
    void ignoraTildesYMayusculas() {
        assertThat(buscar("camara")).containsExactly("Cámara réflex EOS 600D");
        assertThat(buscar("CÁMARA")).containsExactly("Cámara réflex EOS 600D");
        assertThat(buscar("lampara")).containsExactly("Lámpara de pie");
        assertThat(buscar("electrica")).containsExactly("Guitarra eléctrica Stratocaster");
    }

    @Test
    void toleraErratas() {
        assertThat(buscar("playstacion")).first().isEqualTo("PlayStation 4 Slim 500 GB");
        assertThat(buscar("guitara")).containsExactly("Guitarra eléctrica Stratocaster");
        assertThat(buscar("stratocater")).containsExactly("Guitarra eléctrica Stratocaster");
    }

    @Test
    void buscaTambienEnCategoriaMarcaYNumeroDeSerie() {
        assertThat(buscar("fotografia")).containsExactly("Cámara réflex EOS 600D");
        assertThat(buscar("sony")).containsExactlyInAnyOrder("PlayStation 4 Slim 500 GB", "Mando DualShock 4");
        assertThat(buscar("MB1234")).containsExactly("PlayStation 4 Slim 500 GB");
    }

    @Test
    void loMasParecidoSaleArriba() {
        assertThat(buscar("mando dualshock")).first().isEqualTo("Mando DualShock 4");
    }

    @Test
    void noDevuelveLoQueNoSeParece() {
        assertThat(buscar("bicicleta")).isEmpty();
        assertThat(buscar("xbox")).isEmpty();
    }

    @Test
    void elFiltroDeEstadoSigueAplicandose() {
        Long camara = servicio.buscar(null, "camara", 0).contenido().stream()
                .filter(a -> deEstaPrueba.contains(a.id())).findFirst().orElseThrow().id();
        servicio.retirar(camara, MotivoRetirada.DETERIORO, null, usuarios.findByEmail("admin@reloop.es").orElseThrow());
        em.flush();
        em.clear();

        assertThat(buscar(EstadoArticulo.EN_TIENDA, "camara")).isEmpty();
        assertThat(buscar(EstadoArticulo.RETIRADO, "camara")).containsExactly("Cámara réflex EOS 600D");
    }

    @Test
    void sinTextoSigueOrdenandoPorFechaDeAlta() {
        assertThat(buscar(null)).hasSize(5);
    }
}
