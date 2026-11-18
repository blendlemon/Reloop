package es.reloop.seguridad;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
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

/** Gestión de usuarios por el administrador de la tienda, comprobada también con el login real. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class UsuarioControllerTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;

    String email; // un email nuevo en cada prueba

    @BeforeEach
    void preparar() {
        email = "nuevo-" + DatosPrueba.unico() + "@reloop.es";
    }

    private static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin@reloop.es")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static RequestPostProcessor empleado() {
        return jwt().jwt(j -> j.subject("empleado@reloop.es")).authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
    }

    private ResultActions crear(String correo, String password) throws Exception {
        return mvc.perform(post("/api/usuarios").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "nombre": "Marta Gil", "email": "%s", "password": "%s", "rol": "EMPLEADO" }
                        """.formatted(correo, password)));
    }

    private long crearYDevolverId() throws Exception {
        String json = crear(email, "secreto123").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions login(String correo, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{ \"email\": \"%s\", \"password\": \"%s\" }".formatted(correo, password)));
    }

    @Test
    void soloElAdministradorGestionaUsuarios() throws Exception {
        mvc.perform(get("/api/usuarios").with(empleado())).andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios").with(empleado()).contentType(MediaType.APPLICATION_JSON).content("""
                { "nombre": "X", "email": "x@reloop.es", "password": "secreto123", "rol": "ADMIN" }"""))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist()); // nunca sale de la API
    }

    @Test
    void elUsuarioCreadoPuedeEntrar() throws Exception {
        crear(email.toUpperCase(), "secreto123") // el email se guarda en minúsculas
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.rol").value("EMPLEADO"))
                .andExpect(jsonPath("$.activo").value(true));

        login(email, "secreto123").andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Marta Gil"));
        login(email.toUpperCase(), "secreto123").andExpect(status().isOk()); // da igual cómo se escriba
        login(email, "otra-clave").andExpect(status().isUnauthorized());
    }

    @Test
    void emailRepetidoYDatosNoValidos() throws Exception {
        crear("admin@reloop.es", "secreto123").andExpect(status().isConflict());
        crear("no-es-un-email", "corta")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.email").exists())
                .andExpect(jsonPath("$.errores.password").exists()); // mínimo 8 caracteres
    }

    @Test
    void desactivarImpideEntrarYReactivarLoDevuelve() throws Exception {
        long id = crearYDevolverId();

        mvc.perform(post("/api/usuarios/{id}/desactivacion", id).with(admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
        login(email, "secreto123").andExpect(status().isUnauthorized());

        mvc.perform(post("/api/usuarios/{id}/reactivacion", id).with(admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(true));
        login(email, "secreto123").andExpect(status().isOk());
    }

    @Test
    void unaSesionAbiertaDejaDeValerAlDesactivar() throws Exception {
        long id = crearYDevolverId();
        RequestPostProcessor suSesion = jwt().jwt(j -> j.subject(email))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLEADO"));
        mvc.perform(post("/api/usuarios/{id}/desactivacion", id).with(admin())).andExpect(status().isOk());

        // UsuarioActual comprueba que siga activo en cada operación
        mvc.perform(post("/api/compras/{id}/anulacion", 1).with(suSesion).contentType(MediaType.APPLICATION_JSON)
                .content("{\"motivo\":\"x\"}")).andExpect(status().isForbidden()); // anular: solo admin
        mvc.perform(post("/api/ventas").with(suSesion).contentType(MediaType.APPLICATION_JSON)
                .content("{\"metodoPago\":\"EFECTIVO\",\"lineas\":[{\"articuloId\":1}]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elAdministradorNoSePuedeDesactivarASiMismo() throws Exception {
        long propio = usuarios.findByEmail("admin@reloop.es").orElseThrow().getId();
        mvc.perform(post("/api/usuarios/{id}/desactivacion", propio).with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    void cambiarLaContrasena() throws Exception {
        long id = crearYDevolverId();

        mvc.perform(put("/api/usuarios/{id}/password", id).with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"password\": \"nueva-clave-1\" }")).andExpect(status().isNoContent());
        login(email, "nueva-clave-1").andExpect(status().isOk());
        login(email, "secreto123").andExpect(status().isUnauthorized());

        mvc.perform(put("/api/usuarios/{id}/password", 999999).with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"password\": \"nueva-clave-1\" }")).andExpect(status().isNotFound());
    }
}
