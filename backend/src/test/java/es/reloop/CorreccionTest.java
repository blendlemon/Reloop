package es.reloop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.CompraDto;
import es.reloop.compras.CompraService;
import es.reloop.compras.CorreccionVendedorRequest;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.ArticuloDto;
import es.reloop.inventario.ArticuloService;
import es.reloop.inventario.Conservacion;
import es.reloop.inventario.CorreccionArticuloRequest;
import es.reloop.inventario.MovimientoDto;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.libro.EntradaLibroRepository;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Regla I2: corrección de datos de un artículo o vendedor con rastro en el historial y en el libro. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CorreccionTest {

    @Autowired CompraService compras;
    @Autowired ArticuloService articulos;
    @Autowired UsuarioRepository usuarios;
    @Autowired EntradaLibroRepository libro;
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;

    Usuario admin;
    CompraDto compra; // 2 artículos de un vendedor nuevo; el primero con la marca mal escrita

    @BeforeEach
    void preparar() {
        admin = usuarios.findByEmail("admin@reloop.es").orElseThrow();
        compra = compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Luis", "García", TipoDocumento.DNI, DatosPrueba.unico(), "C/ Mayor 1", null),
                List.of(articulo("PlayStation 4", "Sonny"), articulo("Mando", "Sony"))), admin);
        releer();
    }

    private static ArticuloRequest articulo(String descripcion, String marca) {
        return new ArticuloRequest(descripcion, "Consolas", marca, null, null, null, Conservacion.BUENO,
                new BigDecimal("80"), new BigDecimal("140"));
    }

    private CorreccionArticuloRequest correccion(String marca, String modelo, String motivo) {
        return new CorreccionArticuloRequest("PlayStation 4", "Consolas", marca, modelo, null, null,
                Conservacion.BUENO, motivo);
    }

    private void releer() {
        em.flush();
        em.clear();
    }

    private Long articulo(int i) {
        return compra.articulos().get(i).id();
    }

    private List<MovimientoDto> historial(Long articuloId) {
        return articulos.detalle(articuloId).historial();
    }

    private EntradaLibro entrada(Long articuloId) {
        return libro.findByArticuloId(articuloId).orElseThrow();
    }

    // ---------- Artículo ----------

    @Test
    void corregirUnArticuloDejaRastroEnElHistorialYEnElLibro() {
        long numero = entrada(articulo(0)).getNumero();

        ArticuloDto corregido = articulos.corregir(articulo(0), correccion("Sony", "CUH-2216A", "Errata al registrar"), admin);
        releer();

        assertThat(corregido.marca()).isEqualTo("Sony");
        assertThat(corregido.modelo()).isEqualTo("CUH-2216A");
        assertThat(historial(articulo(0))).last().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoMovimiento.CORRECCION);
            assertThat(m.detalle()).isEqualTo("Marca: Sonny → Sony; Modelo: — → CUH-2216A · Motivo: Errata al registrar");
        });
        EntradaLibro e = entrada(articulo(0));
        assertThat(e.getObservaciones()).isEqualTo(
                "Corrección: Marca: Sonny → Sony; Modelo: — → CUH-2216A · Motivo: Errata al registrar");
        assertThat(e.getNumero()).isEqualTo(numero); // la entrada no cambia de número
        assertThat(e.isAnulada()).isFalse();
    }

    @Test
    void sinNingunCambioDa409() {
        assertThatThrownBy(() -> articulos.corregir(articulo(0), correccion("Sonny", "  ", "Nada"), admin))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("ningún dato distinto");
    }

    @Test
    void unArticuloAnuladoNoSeCorrige() {
        compras.anular(compra.id(), "Error", admin);
        releer();
        assertThatThrownBy(() -> articulos.corregir(articulo(0), correccion("Sony", null, "Errata"), admin))
                .isInstanceOf(ReglaNegocioException.class);
    }

    // ---------- Vendedor ----------

    private CorreccionVendedorRequest vendedor(String documento, String domicilio) {
        return new CorreccionVendedorRequest("Luis", "García", TipoDocumento.DNI, documento, domicilio, null,
                "Domicilio mal copiado");
    }

    @Test
    void corregirUnVendedorAnotaLasEntradasDeTodosSusArticulos() {
        String documento = compra.vendedor().numeroDocumento();

        compras.corregirVendedor(compra.vendedor().id(), vendedor(documento, "C/ Mayor 10, 2.º B"), admin);
        releer();

        assertThat(compras.buscarVendedor(documento).domicilio()).isEqualTo("C/ Mayor 10, 2.º B");
        for (int i = 0; i < 2; i++) {
            assertThat(entrada(articulo(i)).getObservaciones())
                    .isEqualTo("Corrección: Vendedor · Domicilio: C/ Mayor 1 → C/ Mayor 10, 2.º B · Motivo: Domicilio mal copiado");
            assertThat(historial(articulo(i))).last()
                    .extracting(MovimientoDto::tipo).isEqualTo(TipoMovimiento.CORRECCION);
        }
    }

    @Test
    void noSePuedeUsarElDocumentoDeOtroVendedor() { // numero_documento es UNIQUE
        String otro = DatosPrueba.unico();
        compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Ana", "Soto", TipoDocumento.DNI, otro, "C/ Sol 2", null),
                List.of(articulo("Reloj", "Casio"))), admin);

        assertThatThrownBy(() -> compras.corregirVendedor(compra.vendedor().id(), vendedor(otro, "C/ Mayor 1"), admin))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining(otro);
    }

    @Test
    void lasAnotacionesSeAcumulanSinPasarDelTamanoDeLaColumna() {
        for (int i = 0; i < 30; i++) {
            articulos.corregir(articulo(0), correccion(i % 2 == 0 ? "Sony" : "Sonny", null,
                    "Motivo largo de la corrección número " + i), admin);
            releer();
        }
        assertThat(entrada(articulo(0)).getObservaciones()).hasSizeLessThanOrEqualTo(1000).endsWith("…");
    }

    // ---------- HTTP ----------

    private static RequestPostProcessor como(String email, String rol) {
        return jwt().jwt(j -> j.subject(email)).authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private static final String CUERPO_ARTICULO = """
            { "descripcion": "PlayStation 4", "categoria": "Consolas", "marca": "Sony",
              "conservacion": "BUENO", "motivo": "Errata" }""";

    @Test
    void soloElAdministradorCorrige() throws Exception {
        mvc.perform(patch("/api/articulos/{id}/correccion", articulo(0)).with(como("empleado@reloop.es", "EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_ARTICULO))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/vendedores/{id}/correccion", compra.vendedor().id())
                        .with(como("empleado@reloop.es", "EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                { "nombre": "Luis", "apellidos": "García", "tipoDocumento": "DNI",
                                  "numeroDocumento": "X", "domicilio": "C/ Mayor 2", "motivo": "Errata" }"""))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/articulos/{id}/correccion", articulo(0)).with(como("admin@reloop.es", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_ARTICULO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marca").value("Sony"));
    }

    @Test
    void elMotivoEsObligatorio() throws Exception {
        mvc.perform(patch("/api/articulos/{id}/correccion", articulo(0)).with(como("admin@reloop.es", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO_ARTICULO.replace("Errata", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").exists());
    }
}
