package es.reloop.libro;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.CompraService;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.inventario.Conservacion;
import es.reloop.seguridad.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Endpoints del libro: códigos HTTP, formato JSON y cabeceras de la descarga CSV. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class LibroControllerTest {

    private static final String HOY = LocalDate.now().toString(); // 2026-11-17

    @Autowired MockMvc mvc;
    @Autowired CompraService compras;
    @Autowired UsuarioRepository usuarios;

    private static RequestPostProcessor empleado() {
        return jwt().jwt(j -> j.subject("empleado@reloop.es"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
    }

    private String registrarCompra() {
        String documento = DatosPrueba.unico();
        compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Lucía", "Pérez Varela", TipoDocumento.DNI, documento, "Rúa Real 12", null),
                List.of(new ArticuloRequest("Guitarra", "Música", null, null, null, null, Conservacion.BUENO,
                        new BigDecimal("60"), new BigDecimal("120")))),
                usuarios.save(DatosPrueba.usuario()));
        return documento;
    }

    @Test
    void consultarDevuelveLasEntradasEnJson() throws Exception {
        String documento = registrarCompra();
        mvc.perform(get("/api/libro").param("desde", HOY).param("hasta", HOY).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.numeroDocumento == '" + documento + "')].descripcion").value("Guitarra"))
                .andExpect(jsonPath("$[?(@.numeroDocumento == '" + documento + "')].vendedor")
                        .value("Lucía Pérez Varela"));
    }

    @Test
    void exportarDescargaUnCsv() throws Exception {
        registrarCompra();
        mvc.perform(get("/api/libro/exportacion").param("desde", HOY).param("hasta", HOY).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=libro-registro.csv"));
    }

    @Test
    void sinFechasOConFechasMalEscritasDa400() throws Exception {
        mvc.perform(get("/api/libro").with(empleado())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/libro").param("desde", "30/11/2026").param("hasta", HOY).with(empleado()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/libro").param("desde", HOY).param("hasta", "2020-01-01").with(empleado()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/api/libro").param("desde", HOY).param("hasta", HOY)).andExpect(status().isUnauthorized());
    }
}
