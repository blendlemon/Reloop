package es.reloop.inventario;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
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

/** Endpoints de inventario: códigos HTTP y permisos. Usa los usuarios que crea DatosIniciales. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ArticuloControllerTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;

    Long id; // artículo EN_TIENDA

    @BeforeEach
    void preparar() {
        Usuario usuario = usuarios.save(DatosPrueba.usuario());
        id = compras.save(DatosPrueba.compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 1))
                .getArticulos().get(0).getId();
    }

    private static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin@reloop.es")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor empleado() {
        return jwt().jwt(j -> j.subject("empleado@reloop.es"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
    }

    @Test
    void detalleConHistorial() throws Exception {
        mvc.perform(get("/api/articulos/{id}", id).with(empleado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.articulo.id").value(id))
                .andExpect(jsonPath("$.articulo.version").doesNotExist()) // no se expone
                .andExpect(jsonPath("$.historial").isArray());
        mvc.perform(get("/api/articulos/{id}", 999999).with(empleado())).andExpect(status().isNotFound());
    }

    @Test
    void cambiarPrecio() throws Exception {
        mvc.perform(patch("/api/articulos/{id}/precio", id).with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"precioVenta\": 19.90}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precioVenta").value(19.90));
        mvc.perform(patch("/api/articulos/{id}/precio", id).with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"precioVenta\": -1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elEmpleadoNoPuedeRetirar() throws Exception {
        mvc.perform(post("/api/articulos/{id}/retirada", id).with(empleado())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"DETERIORO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorRetiraYReactiva() throws Exception {
        mvc.perform(post("/api/articulos/{id}/retirada", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"DETERIORO\", \"detalle\": \"No enciende\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RETIRADO"));
        mvc.perform(post("/api/articulos/{id}/reactivacion", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"detalle\": \"Reparado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_TIENDA"));
    }

    @Test
    void reactivarUnArticuloEnTiendaDa409() throws Exception {
        mvc.perform(post("/api/articulos/{id}/reactivacion", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"detalle\": \"Reparado\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void retirarConUnMotivoQueNoEstaEnLaListaDa400() throws Exception {
        mvc.perform(post("/api/articulos/{id}/retirada", id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"ME_APETECE\"}"))
                .andExpect(status().isBadRequest());
    }
}
