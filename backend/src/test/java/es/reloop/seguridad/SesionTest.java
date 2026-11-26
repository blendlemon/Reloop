package es.reloop.seguridad;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Un token deja de valer al instante al desactivar al usuario o cambiar su contraseña, aunque no haya
 * caducado (ValidadorSesion). Se usan tokens reales del login: los simulados con jwt() no pasan por
 * el validador.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class SesionTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;

    Usuario empleado;
    Usuario otro;
    String tokenAdmin;

    @BeforeEach
    void preparar() throws Exception {
        empleado = usuarios.save(new Usuario("Marta", "marta-" + DatosPrueba.unico() + "@reloop.es",
                passwordEncoder.encode("secreto123"), Rol.EMPLEADO));
        otro = usuarios.save(new Usuario("Pablo", "pablo-" + DatosPrueba.unico() + "@reloop.es",
                passwordEncoder.encode("secreto123"), Rol.EMPLEADO));
        tokenAdmin = login("admin@reloop.es", "admin123");
    }

    private String login(String email, String password) throws Exception {
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"email\": \"%s\", \"password\": \"%s\" }".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    /** Una consulta cualquiera (GET), que no pasa por UsuarioActual: solo la protege el token */
    private ResultActions consultar(String token) throws Exception {
        return mvc.perform(get("/api/articulos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private void comoAdmin(String metodo, String ruta, String cuerpo) throws Exception {
        var peticion = metodo.equals("PUT") ? put(ruta) : post(ruta);
        mvc.perform(peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    void unTokenValidoFunciona() throws Exception {
        consultar(login(empleado.getEmail(), "secreto123")).andExpect(status().isOk());
    }

    @Test
    void alDesactivarloSuTokenDejaDeValerTambienParaConsultar() throws Exception {
        String token = login(empleado.getEmail(), "secreto123");
        String tokenDelOtro = login(otro.getEmail(), "secreto123");

        comoAdmin("POST", "/api/usuarios/" + empleado.getId() + "/desactivacion", "");

        consultar(token).andExpect(status().isUnauthorized());
        consultar(tokenDelOtro).andExpect(status().isOk()); // a los demás no les afecta
    }

    @Test
    void trasReactivarloElTokenAntiguoSigueSinValer() throws Exception {
        String token = login(empleado.getEmail(), "secreto123");
        comoAdmin("POST", "/api/usuarios/" + empleado.getId() + "/desactivacion", "");
        comoAdmin("POST", "/api/usuarios/" + empleado.getId() + "/reactivacion", "");

        consultar(token).andExpect(status().isUnauthorized());                         // la sesión antigua, cerrada
        consultar(login(empleado.getEmail(), "secreto123")).andExpect(status().isOk()); // vuelve a entrar
    }

    @Test
    void alCambiarLaContrasenaSeCierranSusSesiones() throws Exception {
        String token = login(empleado.getEmail(), "secreto123");
        comoAdmin("PUT", "/api/usuarios/" + empleado.getId() + "/password", "{ \"password\": \"nueva-clave-1\" }");

        consultar(token).andExpect(status().isUnauthorized());
        consultar(login(empleado.getEmail(), "nueva-clave-1")).andExpect(status().isOk());
    }

    @Test
    void unTokenFalsificadoOMalFormadoNoVale() throws Exception {
        String token = login(empleado.getEmail(), "secreto123");
        String alterado = token.substring(0, token.length() - 4) + "AAAA"; // firma rota
        consultar(alterado).andExpect(status().isUnauthorized());
        consultar("no-es-un-token").andExpect(status().isUnauthorized());
    }
}
