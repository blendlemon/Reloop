package es.reloop.compras;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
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
 * Endpoints de compras y vendedores: rutas, validación, seguridad y códigos HTTP.
 * Usa los usuarios que crea DatosIniciales al arrancar (admin@reloop.es y empleado@reloop.es).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CompraControllerTest {

    @Autowired MockMvc mvc;

    private static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin@reloop.es")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor empleado() {
        return jwt().jwt(j -> j.subject("empleado@reloop.es"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
    }

    private static String compraJson(String documento) {
        return """
                {
                  "vendedor": { "nombre": "Luis", "apellidos": "García López", "tipoDocumento": "DNI",
                                "numeroDocumento": "%s", "domicilio": "C/ Mayor 1" },
                  "articulos": [
                    { "descripcion": "Consola", "categoria": "Electrónica", "conservacion": "BUENO",
                      "precioCompra": 40.00, "precioVenta": 90.00 }
                  ]
                }
                """.formatted(documento);
    }

    /** Registra una compra y devuelve su id. */
    private long registrarCompra(String documento) throws Exception {
        String respuesta = mvc.perform(post("/api/compras").with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content(compraJson(documento)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(respuesta.replaceAll("^\\{\"id\":(\\d+),.*$", "$1").trim());
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/api/compras")).andExpect(status().isUnauthorized());
    }

    @Test
    void registrarDa201ConLaCompra() throws Exception {
        mvc.perform(post("/api/compras").with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content(compraJson(DatosPrueba.unico())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("REGISTRADA"))
                .andExpect(jsonPath("$.usuario").value("Empleado"))
                .andExpect(jsonPath("$.articulos[0].estado").value("EN_TIENDA"))
                .andExpect(jsonPath("$.articulos[0].numeroLibro").isNumber()); // el número del libro asignado
    }

    @Test
    void registrarConDatosNoValidosDa400ConLosCampos() throws Exception {
        String sinArticulos = """
                { "vendedor": { "nombre": "", "apellidos": "García", "tipoDocumento": "DNI",
                                "numeroDocumento": "1", "domicilio": "C/ Mayor 1" },
                  "articulos": [] }
                """;
        mvc.perform(post("/api/compras").with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content(sinArticulos))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores['vendedor.nombre']").exists())
                .andExpect(jsonPath("$.errores.articulos").exists());
    }

    @Test
    void listarDa200Paginado() throws Exception {
        registrarCompra(DatosPrueba.unico());
        mvc.perform(get("/api/compras").param("pagina", "0").with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.contenido").isArray());
    }

    @Test
    void elEmpleadoNoPuedeAnularDa403() throws Exception {
        long id = registrarCompra(DatosPrueba.unico());
        mvc.perform(post("/api/compras/{id}/anulacion", id).with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"Error\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorAnulaDa200() throws Exception {
        long id = registrarCompra(DatosPrueba.unico());
        mvc.perform(post("/api/compras/{id}/anulacion", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"Error\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
    }

    @Test
    void anularDosVecesDa409() throws Exception {
        long id = registrarCompra(DatosPrueba.unico());
        String motivo = "{\"motivo\": \"Error\"}";
        mvc.perform(post("/api/compras/{id}/anulacion", id).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(motivo)).andExpect(status().isOk());
        mvc.perform(post("/api/compras/{id}/anulacion", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(motivo))
                .andExpect(status().isConflict());
    }

    @Test
    void anularSinMotivoDa400() throws Exception {
        long id = registrarCompra(DatosPrueba.unico());
        mvc.perform(post("/api/compras/{id}/anulacion", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anularUnaCompraQueNoExisteDa404() throws Exception {
        mvc.perform(post("/api/compras/{id}/anulacion", 999999).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"Error\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void buscarVendedorPorDocumento() throws Exception {
        String documento = DatosPrueba.unico();
        registrarCompra(documento);

        mvc.perform(get("/api/vendedores").param("documento", documento).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroDocumento").value(documento))
                .andExpect(jsonPath("$.nombre").value("Luis"));
        mvc.perform(get("/api/vendedores").param("documento", "NO-EXISTE").with(empleado()))
                .andExpect(status().isNotFound());
    }
}
