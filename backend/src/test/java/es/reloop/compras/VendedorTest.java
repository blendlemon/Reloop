package es.reloop.compras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Conservacion;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.libro.EntradaLibroDto;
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

/**
 * Datos de los vendedores: un cambio real (mudanza) no altera el libro registro, porque cada entrada
 * guarda los datos de cuando se hizo la compra; corregir un dato mal tomado sí, con anotación.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class VendedorTest {

    @Autowired VendedorService vendedores;
    @Autowired CompraService compras;
    @Autowired UsuarioRepository usuarios;
    @Autowired EntradaLibroRepository libro;
    @Autowired MovimientoRepository movimientos;
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;

    Usuario admin;
    String documento;
    CompraDto compra; // 2 artículos de Lucía Pérez, que vive en «C/ Mayor 1»

    @BeforeEach
    void preparar() {
        admin = usuarios.findByEmail("admin@reloop.es").orElseThrow();
        documento = DatosPrueba.unico();
        compra = comprar("C/ Mayor 1");
        releer();
    }

    private CompraDto comprar(String domicilio) {
        return compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Lucía", "Pérez Varela", TipoDocumento.DNI, documento, domicilio, null),
                List.of(articulo("Consola"), articulo("Reloj"))), admin);
    }

    private static ArticuloRequest articulo(String descripcion) {
        return new ArticuloRequest(descripcion, "Varios", null, null, null, null, Conservacion.BUENO,
                new BigDecimal("10"), new BigDecimal("20"));
    }

    private CambioVendedorRequest cambio(String domicilio, String telefono, TipoCambioVendedor tipo, String motivo) {
        return new CambioVendedorRequest("Lucía", "Pérez Varela", TipoDocumento.DNI, documento, domicilio, telefono,
                tipo, motivo);
    }

    private void releer() {
        em.flush();
        em.clear();
    }

    private List<EntradaLibro> entradas(CompraDto c) {
        return c.articulos().stream().map(a -> libro.findByArticuloId(a.id()).orElseThrow()).toList();
    }

    private List<TipoMovimiento> historial(Long articuloId) {
        return movimientos.findByArticuloIdOrderByFechaHoraAsc(articuloId).stream().map(Movimiento::getTipo).toList();
    }

    @Test
    void unCambioRealNoAlteraElLibroDeLasComprasAnteriores() {
        vendedores.cambiar(compra.vendedor().id(), cambio("C/ Nueva 5", null, TipoCambioVendedor.ACTUALIZACION,
                "Se ha mudado"), admin);
        releer();

        assertThat(compras.buscarVendedor(documento).domicilio()).isEqualTo("C/ Nueva 5");
        for (EntradaLibro e : entradas(compra)) {
            assertThat(e.getVendedorDomicilio()).isEqualTo("C/ Mayor 1");               // el de entonces
            assertThat(EntradaLibroDto.desde(e).domicilio()).isEqualTo("C/ Mayor 1");   // también en la API y el CSV
            assertThat(e.getObservaciones()).isNull();                                 // sin anotaciones
            assertThat(historial(e.getArticulo().getId())).containsExactly(TipoMovimiento.ALTA);
        }

        // Una compra nueva ya lleva el domicilio nuevo
        CompraDto nueva = comprar("C/ Nueva 5");
        releer();
        assertThat(entradas(nueva)).allMatch(e -> e.getVendedorDomicilio().equals("C/ Nueva 5"));

        // Y el cambio queda en el historial del vendedor
        VendedorDetalleDto ficha = vendedores.detalle(compra.vendedor().id());
        assertThat(ficha.compras()).hasSize(2);
        assertThat(ficha.cambios()).singleElement().satisfies(c -> {
            assertThat(c.tipo()).isEqualTo(TipoCambioVendedor.ACTUALIZACION);
            assertThat(c.detalle()).isEqualTo("Domicilio: C/ Mayor 1 → C/ Nueva 5 · Motivo: Se ha mudado");
            assertThat(c.usuario()).isEqualTo("Administración");
        });
    }

    @Test
    void corregirUnDatoMalTomadoLoCorrigeYAnotaEnElLibro() {
        vendedores.cambiar(compra.vendedor().id(), cambio("C/ Mayor 10", null, TipoCambioVendedor.CORRECCION,
                "Número mal copiado"), admin);
        releer();

        for (EntradaLibro e : entradas(compra)) {
            assertThat(e.getVendedorDomicilio()).isEqualTo("C/ Mayor 10");
            assertThat(e.getObservaciones()).isEqualTo(
                    "Corrección: Vendedor · Domicilio: C/ Mayor 1 → C/ Mayor 10 · Motivo: Número mal copiado");
            assertThat(historial(e.getArticulo().getId()))
                    .containsExactly(TipoMovimiento.ALTA, TipoMovimiento.CORRECCION);
        }
        assertThat(vendedores.detalle(compra.vendedor().id()).cambios())
                .extracting(CambioVendedorDto::tipo).containsExactly(TipoCambioVendedor.CORRECCION);
    }

    @Test
    void unaCorreccionDespuesDeUnaMudanzaNoTocaLasComprasAnteriores() {
        Long id = compra.vendedor().id();
        vendedores.cambiar(id, cambio("C/ Nueva 5", null, TipoCambioVendedor.ACTUALIZACION, "Se ha mudado"), admin);
        CompraDto despues = comprar("C/ Nueva 5");
        releer();

        // El domicilio nuevo se copió mal: era el 15
        vendedores.cambiar(id, cambio("C/ Nueva 15", null, TipoCambioVendedor.CORRECCION, "Número mal copiado"), admin);
        releer();

        for (EntradaLibro e : entradas(compra)) { // compras de antes de la mudanza: su domicilio era correcto
            assertThat(e.getVendedorDomicilio()).isEqualTo("C/ Mayor 1");
            assertThat(e.getObservaciones()).isNull();
            assertThat(historial(e.getArticulo().getId())).containsExactly(TipoMovimiento.ALTA);
        }
        for (EntradaLibro e : entradas(despues)) { // compras con el domicilio mal copiado: se corrigen
            assertThat(e.getVendedorDomicilio()).isEqualTo("C/ Nueva 15");
            assertThat(e.getObservaciones()).isEqualTo(
                    "Corrección: Vendedor · Domicilio: C/ Nueva 5 → C/ Nueva 15 · Motivo: Número mal copiado");
        }
    }

    @Test
    void elTelefonoNoFiguraEnElLibro() {
        vendedores.cambiar(compra.vendedor().id(), cambio("C/ Mayor 1", "600111222", TipoCambioVendedor.CORRECCION,
                "Faltaba el teléfono"), admin);
        releer();

        for (EntradaLibro e : entradas(compra)) {
            assertThat(e.getObservaciones()).isNull();
            assertThat(historial(e.getArticulo().getId())).containsExactly(TipoMovimiento.ALTA);
        }
        assertThat(vendedores.detalle(compra.vendedor().id()).cambios()).singleElement()
                .extracting(CambioVendedorDto::detalle).isEqualTo("Teléfono: — → 600111222 · Motivo: Faltaba el teléfono");
    }

    @Test
    void sinCambiosODocumentoDeOtroVendedorDa409() {
        Long id = compra.vendedor().id();
        assertThatThrownBy(() -> vendedores.cambiar(id, cambio("C/ Mayor 1", null, TipoCambioVendedor.ACTUALIZACION,
                "Nada"), admin)).isInstanceOf(ReglaNegocioException.class);

        String otro = DatosPrueba.unico();
        compras.registrar(new NuevaCompraRequest(new VendedorRequest("Ana", "Soto", TipoDocumento.DNI, otro, "C/ Sol 2", null),
                List.of(articulo("Lámpara"))), admin);
        var conDocumentoAjeno = new CambioVendedorRequest("Lucía", "Pérez Varela", TipoDocumento.DNI, otro,
                "C/ Mayor 1", null, TipoCambioVendedor.CORRECCION, "Errata");
        assertThatThrownBy(() -> vendedores.cambiar(id, conDocumentoAjeno, admin))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining(otro);
    }

    @Test
    void laListaBuscaSinTildesPorNombreApellidosODocumento() {
        Long id = compra.vendedor().id();
        for (String texto : List.of("lucia", "PEREZ", documento.substring(0, 5))) {
            assertThat(vendedores.listar(texto, 0).contenido())
                    .filteredOn(r -> r.vendedor().id().equals(id))
                    .singleElement()
                    .satisfies(r -> assertThat(r.numCompras()).isEqualTo(1));
        }
        assertThat(vendedores.listar("zzzz-nadie", 0).contenido()).isEmpty();
    }

    // ---------- HTTP ----------

    private static RequestPostProcessor como(String email, String rol) {
        return jwt().jwt(j -> j.subject(email)).authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private String cuerpo(String tipo, String motivo) {
        return """
                { "nombre": "Lucía", "apellidos": "Pérez Varela", "tipoDocumento": "DNI", "numeroDocumento": "%s",
                  "domicilio": "C/ Nueva 5", "tipo": %s, "motivo": "%s" }
                """.formatted(documento, tipo == null ? "null" : "\"" + tipo + "\"", motivo);
    }

    @Test
    void todosConsultanYSoloElAdministradorCambia() throws Exception {
        Long id = compra.vendedor().id();
        RequestPostProcessor empleado = como("empleado@reloop.es", "EMPLEADO");

        mvc.perform(get("/api/vendedores/lista").param("texto", "lucia").with(empleado)).andExpect(status().isOk());
        mvc.perform(get("/api/vendedores/{id}", id).with(empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendedor.nombre").value("Lucía"))
                .andExpect(jsonPath("$.compras.length()").value(1));
        mvc.perform(patch("/api/vendedores/{id}", id).with(empleado).contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo("ACTUALIZACION", "Se ha mudado"))).andExpect(status().isForbidden());

        mvc.perform(patch("/api/vendedores/{id}", id).with(como("admin@reloop.es", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo("ACTUALIZACION", "Se ha mudado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domicilio").value("C/ Nueva 5"));
        mvc.perform(get("/api/vendedores/{id}", 999999).with(empleado)).andExpect(status().isNotFound());
    }

    @Test
    void motivoYTipoSonObligatorios() throws Exception {
        mvc.perform(patch("/api/vendedores/{id}", compra.vendedor().id()).with(como("admin@reloop.es", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(null, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").exists())
                .andExpect(jsonPath("$.errores.tipo").exists());
    }
}
