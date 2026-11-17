package es.reloop.ventas;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.Compra;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.inventario.Articulo;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Endpoints de ventas: venta (V1-V3) y ticket PDF. Usa empleado@reloop.es, que crea DatosIniciales. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class VentaControllerTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;

    List<Articulo> enTienda; // 2 artículos EN_TIENDA con PVP 25,00

    @BeforeEach
    void preparar() {
        Usuario usuario = usuarios.save(DatosPrueba.usuario());
        Compra compra = compras.save(DatosPrueba.compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 2));
        enTienda = compra.getArticulos();
    }

    private static RequestPostProcessor empleado() {
        return jwt().jwt(j -> j.subject("empleado@reloop.es"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
    }

    private static String ventaJson(String lineas) {
        return "{ \"metodoPago\": \"EFECTIVO\", \"lineas\": [" + lineas + "] }";
    }

    private static String linea(Long articuloId, String precio) {
        return precio == null
                ? "{ \"articuloId\": %d }".formatted(articuloId)
                : "{ \"articuloId\": %d, \"precio\": %s }".formatted(articuloId, precio);
    }

    private ResultActions vender(String json) throws Exception {
        return mvc.perform(post("/api/ventas").with(empleado())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void venderDa201ConTicketYPrecios() throws Exception {
        Long a = enTienda.get(0).getId();
        Long b = enTienda.get(1).getId();

        vender(ventaJson(linea(a, null) + "," + linea(b, "20.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroTicket").value(matchesPattern("T\\d{4}-\\d{6}"))) // V4
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.total").value(45.00)) // 25,00 de PVP (V3) + 20,00 rebajado
                .andExpect(jsonPath("$.lineas.length()").value(2));
    }

    @Test
    void venderUnArticuloYaVendidoDa409() throws Exception { // V2
        Long a = enTienda.get(0).getId();
        vender(ventaJson(linea(a, null))).andExpect(status().isCreated());
        vender(ventaJson(linea(a, null))).andExpect(status().isConflict());
    }

    @Test
    void articuloRepetidoEnLaVentaDa409() throws Exception { // V1
        Long a = enTienda.get(0).getId();
        vender(ventaJson(linea(a, null) + "," + linea(a, null))).andExpect(status().isConflict());
    }

    @Test
    void articuloQueNoExisteDa404() throws Exception {
        vender(ventaJson(linea(-1L, null))).andExpect(status().isNotFound());
    }

    @Test
    void ventaSinLineasDa400() throws Exception {
        vender(ventaJson("")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.lineas").exists());
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(post("/api/ventas").contentType(MediaType.APPLICATION_JSON)
                .content(ventaJson(linea(enTienda.get(0).getId(), null)))).andExpect(status().isUnauthorized());
    }

    @Test
    void ticketDevuelveUnPdf() throws Exception {
        String respuesta = vender(ventaJson(linea(enTienda.get(0).getId(), null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(respuesta.replaceAll("^\\{\"id\":(\\d+),.*$", "$1").trim());

        mvc.perform(get("/api/ventas/{id}/ticket", id).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "inline; filename=ticket-" + id + ".pdf"));
    }

    @Test
    void ticketDeUnaVentaQueNoExisteDa404() throws Exception {
        mvc.perform(get("/api/ventas/{id}/ticket", 999999).with(empleado())).andExpect(status().isNotFound());
    }

    // ---------- listar, detalle, anulación y devoluciones ----------

    private static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin@reloop.es")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    /** Vende el primer artículo y devuelve la respuesta JSON de la venta. */
    private String venderUno() throws Exception {
        return vender(ventaJson(linea(enTienda.get(0).getId(), null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static long lineaId(String json) {
        return ((Number) JsonPath.read(json, "$.lineas[0].id")).longValue();
    }

    private ResultActions anular(long ventaId, RequestPostProcessor quien, String motivo) throws Exception {
        return mvc.perform(post("/api/ventas/{id}/anulacion", ventaId).with(quien)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"" + motivo + "\"}"));
    }

    private ResultActions devolver(long ventaId, String cuerpo) throws Exception {
        return mvc.perform(post("/api/ventas/{id}/devoluciones", ventaId).with(empleado())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String devolucionJson(long lineaId, String destino) {
        return "{ \"lineaId\": %d, \"motivo\": \"No funciona\", \"destino\": \"%s\" }".formatted(lineaId, destino);
    }

    @Test
    void listarYDetalle() throws Exception {
        long id = id(venderUno());

        mvc.perform(get("/api/ventas").param("pagina", "0").with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.contenido[0].id").value(id)); // la más reciente primero
        mvc.perform(get("/api/ventas/{id}", id).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas[0].articuloId").value(enTienda.get(0).getId()));
        mvc.perform(get("/api/ventas/{id}", 999999).with(empleado())).andExpect(status().isNotFound());
    }

    @Test
    void elEmpleadoNoPuedeAnularDa403() throws Exception { // D2: solo administrador
        anular(id(venderUno()), empleado(), "Error").andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorAnulaDa200YLaSegundaVez409() throws Exception { // D2
        long id = id(venderUno());
        anular(id, admin(), "Artículo equivocado")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"))
                .andExpect(jsonPath("$.motivoAnulacion").value("Artículo equivocado"));
        anular(id, admin(), "Otra vez").andExpect(status().isConflict());
    }

    @Test
    void anularSinMotivoDa400() throws Exception {
        anular(id(venderUno()), admin(), "").andExpect(status().isBadRequest());
    }

    @Test
    void devolverDa201YNoSePuedeRepetir() throws Exception { // D1 y caso 6
        String venta = venderUno();
        String cuerpo = devolucionJson(lineaId(venta), "EN_TIENDA");

        devolver(id(venta), cuerpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.lineas[0].devolucion.destino").value("EN_TIENDA"))
                .andExpect(jsonPath("$.lineas[0].devolucion.importe").value(25.00));
        devolver(id(venta), cuerpo).andExpect(status().isConflict());
    }

    @Test
    void noSeAnulaUnaVentaConDevolucionesDa409() throws Exception { // D2
        String venta = venderUno();
        devolver(id(venta), devolucionJson(lineaId(venta), "RETIRADO")).andExpect(status().isCreated());
        anular(id(venta), admin(), "Error").andExpect(status().isConflict());
    }

    @Test
    void devolucionNoValidaDa400() throws Exception {
        String venta = venderUno();
        devolver(id(venta), "{ \"lineaId\": " + lineaId(venta) + ", \"motivo\": \"\" }")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").exists())
                .andExpect(jsonPath("$.errores.destino").exists());
    }

    @Test
    void devolverUnaLineaDeOtraVentaDa404() throws Exception {
        String venta = venderUno();
        devolver(id(venta) + 999, devolucionJson(lineaId(venta), "EN_TIENDA")).andExpect(status().isNotFound());
    }
}
