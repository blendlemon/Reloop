package es.reloop.ventas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Reglas V1-V4 y D1-D2 a través del servicio, contra PostgreSQL. Cada prueba se deshace al terminar. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class VentaServiceTest {

    @Autowired VentaService servicio;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;
    @Autowired ArticuloRepository articulos;
    @Autowired MovimientoRepository movimientos;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

    Usuario usuario;
    List<Articulo> enTienda; // 2 artículos EN_TIENDA con PVP 25,00

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(DatosPrueba.usuario());
        enTienda = compras.save(DatosPrueba.compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 2))
                .getArticulos();
    }

    private VentaDto venderLosDos() {
        return servicio.vender(new NuevaVentaRequest(MetodoPago.EFECTIVO, List.of(
                new LineaVentaRequest(enTienda.get(0).getId(), null),
                new LineaVentaRequest(enTienda.get(1).getId(), null))), usuario);
    }

    private EstadoArticulo estado(Articulo a) {
        return articulos.findById(a.getId()).orElseThrow().getEstado();
    }

    /** Cambia la fecha de la venta en la base de datos para simular que se hizo hace unos días. */
    private void retrasarVenta(Long ventaId, int dias) {
        em.flush();
        jdbc.update("UPDATE venta SET fecha_hora = fecha_hora - make_interval(days => ?) WHERE id = ?", dias, ventaId);
        em.clear();
    }

    // El caso 4 de la guía (V2: si un artículo no está disponible no se vende ninguno) necesita un
    // rollback real, así que está en ContadorYConcurrenciaTest, que no es @Transactional.

    @Test
    void anularDevuelveLosArticulosATiendaYAnotaElHistorial() { // caso 8 de la guía (D2)
        VentaDto venta = venderLosDos();
        VentaDto anulada = servicio.anular(venta.id(), "Artículo equivocado", usuario);

        assertThat(anulada.estado()).isEqualTo(EstadoVenta.ANULADA);
        assertThat(anulada.motivoAnulacion()).isEqualTo("Artículo equivocado");
        assertThat(estado(enTienda.get(0))).isEqualTo(EstadoArticulo.EN_TIENDA);
        assertThat(movimientos.findByArticuloIdOrderByFechaHoraAsc(enTienda.get(0).getId()))
                .extracting(Movimiento::getTipo)
                .containsExactly(TipoMovimiento.VENTA, TipoMovimiento.ANULACION_VENTA);
    }

    @Test
    void noSeAnulaUnaVentaDeOtroDia() { // D2
        VentaDto venta = venderLosDos();
        retrasarVenta(venta.id(), 1);

        assertThatThrownBy(() -> servicio.anular(venta.id(), "Error", usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void devolucionDentroDePlazo() { // caso 5 de la guía (D1)
        VentaDto venta = venderLosDos();
        Long lineaApta = venta.lineas().get(0).id();
        Long lineaRota = venta.lineas().get(1).id();

        servicio.devolver(venta.id(), new DevolucionRequest(lineaApta, "No le gusta", DestinoDevolucion.EN_TIENDA), usuario);
        VentaDto despues = servicio.devolver(venta.id(),
                new DevolucionRequest(lineaRota, "No enciende", DestinoDevolucion.RETIRADO), usuario);

        assertThat(estado(enTienda.get(0))).isEqualTo(EstadoArticulo.EN_TIENDA);
        assertThat(estado(enTienda.get(1))).isEqualTo(EstadoArticulo.RETIRADO);
        assertThat(despues.estado()).isEqualTo(EstadoVenta.COMPLETADA); // la venta no se anula
        assertThat(despues.lineas()).allMatch(l -> l.devolucion() != null);
        assertThat(movimientos.findByArticuloIdOrderByFechaHoraAsc(enTienda.get(1).getId()))
                .extracting(Movimiento::getTipo)
                .containsExactly(TipoMovimiento.VENTA, TipoMovimiento.DEVOLUCION);
    }

    @Test
    void devolucionFueraDePlazo() { // caso 5 de la guía (D1)
        VentaDto venta = venderLosDos();
        retrasarVenta(venta.id(), 31);

        assertThatThrownBy(() -> servicio.devolver(venta.id(),
                new DevolucionRequest(venta.lineas().get(0).id(), "Tarde", DestinoDevolucion.EN_TIENDA), usuario))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("plazo");
    }

    @Test
    void unaLineaNoSeDevuelveDosVeces() { // caso 6 de la guía
        VentaDto venta = venderLosDos();
        DevolucionRequest req = new DevolucionRequest(venta.lineas().get(0).id(), "Defecto", DestinoDevolucion.RETIRADO);
        servicio.devolver(venta.id(), req, usuario);

        assertThatThrownBy(() -> servicio.devolver(venta.id(), req, usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void noSeAnulaUnaVentaConDevoluciones() { // D2
        VentaDto venta = venderLosDos();
        servicio.devolver(venta.id(),
                new DevolucionRequest(venta.lineas().get(0).id(), "Defecto", DestinoDevolucion.RETIRADO), usuario);

        assertThatThrownBy(() -> servicio.anular(venta.id(), "Error", usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void laLineaTieneQueSerDeEsaVenta() {
        VentaDto venta = venderLosDos();
        assertThatThrownBy(() -> servicio.devolver(venta.id() + 999,
                new DevolucionRequest(venta.lineas().get(0).id(), "Defecto", DestinoDevolucion.RETIRADO), usuario))
                .isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> servicio.devolver(venta.id(),
                new DevolucionRequest(-1L, "Defecto", DestinoDevolucion.RETIRADO), usuario))
                .isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void detalleYListar() {
        VentaDto venta = venderLosDos();
        assertThat(servicio.detalle(venta.id()).lineas()).hasSize(2);
        assertThat(servicio.listar(0).contenido().get(0).id()).isEqualTo(venta.id());
        assertThatThrownBy(() -> servicio.detalle(-1L)).isInstanceOf(NoEncontradoException.class);
    }
}
