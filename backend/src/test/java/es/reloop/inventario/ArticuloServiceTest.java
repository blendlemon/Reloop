package es.reloop.inventario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** Reglas I1 e I3 a través del servicio, contra PostgreSQL. Cada prueba se deshace al terminar. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ArticuloServiceTest {

    @Autowired ArticuloService servicio;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;

    Usuario usuario;
    Articulo articulo; // EN_TIENDA, PVP 25,00

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(DatosPrueba.usuario());
        articulo = compras.save(DatosPrueba.compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 1))
                .getArticulos().get(0);
    }

    private List<MovimientoDto> historial() {
        return servicio.detalle(articulo.getId()).historial();
    }

    @Test
    void cambiarPrecioGuardaAnteriorYNuevoEnElHistorial() { // I1
        ArticuloDto dto = servicio.cambiarPrecio(articulo.getId(), new BigDecimal("19.90"), usuario);

        assertThat(dto.precioVenta()).isEqualByComparingTo("19.90");
        assertThat(historial()).singleElement().satisfies(m -> {
            assertThat(m.tipo()).isEqualTo(TipoMovimiento.CAMBIO_PRECIO);
            assertThat(m.detalle()).contains("25.00").contains("19.90");
        });
    }

    @Test
    void noSeCambiaElPrecioDeUnArticuloVendido() {
        articulo.vender();
        assertThatThrownBy(() -> servicio.cambiarPrecio(articulo.getId(), BigDecimal.TEN, usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void retirarYReactivarDejanRastro() { // I3
        ArticuloDto retirado = servicio.retirar(articulo.getId(), MotivoRetirada.DETERIORO, "No enciende", usuario);
        assertThat(retirado.estado()).isEqualTo(EstadoArticulo.RETIRADO);

        ArticuloDto reactivado = servicio.reactivar(articulo.getId(), "Reparado", usuario);
        assertThat(reactivado.estado()).isEqualTo(EstadoArticulo.EN_TIENDA);

        assertThat(historial()).extracting(MovimientoDto::tipo)
                .containsExactly(TipoMovimiento.RETIRADA, TipoMovimiento.REACTIVACION);
        assertThat(historial().get(0).detalle()).isEqualTo("DETERIORO · No enciende");
    }

    @Test
    void retirarSinDetalleGuardaSoloElMotivo() {
        servicio.retirar(articulo.getId(), MotivoRetirada.DONACION, null, usuario);
        assertThat(historial().get(0).detalle()).isEqualTo("DONACION");
    }

    @Test
    void noSeReactivaUnArticuloQueNoEstaRetirado() {
        assertThatThrownBy(() -> servicio.reactivar(articulo.getId(), "Error", usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void detalleDeUnArticuloQueNoExisteDa404() {
        assertThatThrownBy(() -> servicio.detalle(-1L)).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> servicio.cambiarPrecio(-1L, BigDecimal.ONE, usuario))
                .isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void buscarFiltraPorEstadoYTexto() {
        servicio.retirar(articulo.getId(), MotivoRetirada.OTRO, null, usuario);

        assertThat(servicio.buscar(EstadoArticulo.RETIRADO, "artículo 1", 0).contenido())
                .extracting(ArticuloDto::id).contains(articulo.getId());
        assertThat(servicio.buscar(EstadoArticulo.EN_TIENDA, null, 0).contenido())
                .extracting(ArticuloDto::id).doesNotContain(articulo.getId());
    }
}
