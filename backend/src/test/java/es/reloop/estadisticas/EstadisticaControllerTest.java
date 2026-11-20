package es.reloop.estadisticas;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import es.reloop.ventas.DestinoDevolucion;
import es.reloop.ventas.DevolucionRequest;
import es.reloop.ventas.LineaVentaRequest;
import es.reloop.ventas.MetodoPago;
import es.reloop.ventas.NuevaVentaRequest;
import es.reloop.ventas.VentaDto;
import es.reloop.ventas.VentaService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Estadísticas de ventas y compras. Los datos se fechan en marzo de 2020 para que no se mezclen con
 * los que crean otras pruebas en la misma base de datos (que llevan la fecha de hoy).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EstadisticaControllerTest {

    @Autowired MockMvc mvc;
    @Autowired CompraService compras;
    @Autowired VentaService ventas;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

    /**
     * Marzo de 2020:
     *   día 2: compra de 3 artículos (30 €) y venta en efectivo (25 €)
     *          + una compra anulada (5 €) y una venta anulada (40 €), que no cuentan
     *   día 5: venta con tarjeta (30 €)
     *   día 6: devolución de la venta con tarjeta (30 €)
     */
    @BeforeEach
    void preparar() {
        Usuario admin = usuarios.findByEmail("admin@reloop.es").orElseThrow();
        CompraDto compra = comprar(admin, "10", "10", "10");
        CompraDto anulada = comprar(admin, "5");
        compras.anular(anulada.id(), "Error", admin);

        VentaDto efectivo = vender(admin, MetodoPago.EFECTIVO, compra.articulos().get(0).id(), "25");
        VentaDto tarjeta = vender(admin, MetodoPago.TARJETA, compra.articulos().get(1).id(), "30");
        VentaDto ventaAnulada = vender(admin, MetodoPago.EFECTIVO, compra.articulos().get(2).id(), "40");
        ventas.anular(ventaAnulada.id(), "Error", admin); // antes de cambiar la fecha: solo se anula el mismo día
        ventas.devolver(tarjeta.id(), new DevolucionRequest(tarjeta.lineas().get(0).id(), "No funciona",
                DestinoDevolucion.EN_TIENDA), admin);
        em.flush();

        fechar("compra", compra.id(), "2020-03-02 10:00");
        fechar("compra", anulada.id(), "2020-03-02 10:30");
        fechar("venta", efectivo.id(), "2020-03-02 11:00");
        fechar("venta", ventaAnulada.id(), "2020-03-02 12:00");
        fechar("venta", tarjeta.id(), "2020-03-05 12:00");
        jdbc.update("""
                UPDATE devolucion SET fecha_hora = '2020-03-06 09:00'
                WHERE linea_venta_id = (SELECT id FROM linea_venta WHERE venta_id = ?)""", tarjeta.id());
    }

    private CompraDto comprar(Usuario usuario, String... preciosCompra) {
        List<ArticuloRequest> lista = java.util.Arrays.stream(preciosCompra)
                .map(p -> new ArticuloRequest("Artículo", "Varios", null, null, null, null, Conservacion.BUENO,
                        new BigDecimal(p), new BigDecimal("50")))
                .toList();
        return compras.registrar(new NuevaCompraRequest(
                new VendedorRequest("Ana", "Soto", TipoDocumento.DNI, DatosPrueba.unico(), "C/ Sol 1", null), lista),
                usuario);
    }

    private VentaDto vender(Usuario usuario, MetodoPago metodo, Long articuloId, String precio) {
        return ventas.vender(new NuevaVentaRequest(metodo,
                List.of(new LineaVentaRequest(articuloId, new BigDecimal(precio)))), usuario);
    }

    private void fechar(String tabla, Long id, String fecha) {
        jdbc.update("UPDATE " + tabla + " SET fecha_hora = ?::timestamp WHERE id = ?", fecha, id);
    }

    private static RequestPostProcessor como(String email, String rol) {
        return jwt().jwt(j -> j.subject(email)).authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private ResultActions estadisticas(String desde, String hasta, String... agrupar) throws Exception {
        var peticion = get("/api/estadisticas").param("desde", desde).param("hasta", hasta)
                .with(como("admin@reloop.es", "ADMIN"));
        if (agrupar.length > 0) {
            peticion = peticion.param("agrupar", agrupar[0]);
        }
        return mvc.perform(peticion);
    }

    @Test
    void soloElAdministrador() throws Exception {
        mvc.perform(get("/api/estadisticas").param("desde", "2020-03-01").param("hasta", "2020-03-10")
                .with(como("empleado@reloop.es", "EMPLEADO"))).andExpect(status().isForbidden());
    }

    @Test
    void sumasPorDiaYMetodoDePago() throws Exception {
        estadisticas("2020-03-01", "2020-03-10")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agrupacion").value("DIA"))
                .andExpect(jsonPath("$.periodos", hasSize(10))) // del 1 al 10, también los días sin nada
                // día 2: la venta en efectivo y la compra; las anuladas no cuentan
                .andExpect(jsonPath("$.periodos[1].inicio").value("2020-03-02"))
                .andExpect(jsonPath("$.periodos[1].ventasEfectivo").value(25.00))
                .andExpect(jsonPath("$.periodos[1].numVentasEfectivo").value(1))
                .andExpect(jsonPath("$.periodos[1].ventasTarjeta").value(0))
                .andExpect(jsonPath("$.periodos[1].compras").value(30.00))
                .andExpect(jsonPath("$.periodos[1].numCompras").value(1))
                // día 3: sin movimientos, a cero
                .andExpect(jsonPath("$.periodos[2].ventasEfectivo").value(0))
                .andExpect(jsonPath("$.periodos[2].compras").value(0))
                // día 5: la venta con tarjeta; día 6: su devolución
                .andExpect(jsonPath("$.periodos[4].ventasTarjeta").value(30.00))
                .andExpect(jsonPath("$.periodos[5].devoluciones").value(30.00));
    }

    @Test
    void totalesDelRango() throws Exception {
        estadisticas("2020-03-01", "2020-03-10")
                .andExpect(jsonPath("$.totales.ventas").value(55.00))
                .andExpect(jsonPath("$.totales.ventasEfectivo").value(25.00))
                .andExpect(jsonPath("$.totales.ventasTarjeta").value(30.00))
                .andExpect(jsonPath("$.totales.numVentas").value(2))
                .andExpect(jsonPath("$.totales.ticketMedio").value(27.50))
                .andExpect(jsonPath("$.totales.compras").value(30.00))
                .andExpect(jsonPath("$.totales.numCompras").value(1))
                .andExpect(jsonPath("$.totales.devoluciones").value(30.00))
                .andExpect(jsonPath("$.totales.devolucionesTarjeta").value(30.00))
                .andExpect(jsonPath("$.totales.devolucionesEfectivo").value(0));
    }

    @Test
    void unRangoLargoSeAgrupaPorMes() throws Exception {
        estadisticas("2020-01-15", "2020-06-10")
                .andExpect(jsonPath("$.agrupacion").value("MES"))
                .andExpect(jsonPath("$.periodos", hasSize(6))) // enero a junio
                .andExpect(jsonPath("$.periodos[2].inicio").value("2020-03-01"))
                .andExpect(jsonPath("$.periodos[2].ventasEfectivo").value(25.00))
                .andExpect(jsonPath("$.periodos[2].ventasTarjeta").value(30.00))
                .andExpect(jsonPath("$.periodos[2].compras").value(30.00))
                .andExpect(jsonPath("$.periodos[0].compras").value(0));
    }

    @Test
    void laAgrupacionSePuedeForzar() throws Exception {
        estadisticas("2020-03-01", "2020-03-31", "MES")
                .andExpect(jsonPath("$.agrupacion").value("MES"))
                .andExpect(jsonPath("$.periodos", hasSize(1)))
                .andExpect(jsonPath("$.totales.ventas").value(55.00));
    }

    @Test
    void rangosNoValidosDan400() throws Exception {
        estadisticas("2020-03-10", "2020-03-01").andExpect(status().isBadRequest()); // al revés
        estadisticas("2015-01-01", "2020-01-01").andExpect(status().isBadRequest()); // más de 3 años
        estadisticas("2020-03-01", "2020-03-10", "SEMANA").andExpect(status().isBadRequest());
    }
}
