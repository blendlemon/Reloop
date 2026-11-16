package es.reloop.inventario;

import static es.reloop.DatosPrueba.articuloEnTienda;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.comun.ReglaNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Máquina de estados del artículo (apartado 3.2), sin base de datos. */
class ArticuloTest {

    @Test
    void naceEnTienda() {
        assertThat(articuloEnTienda().getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
    }

    @Test
    void seVendeSoloSiEstaEnTienda() {
        Articulo articulo = articuloEnTienda();
        articulo.vender();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.VENDIDO);

        assertThatThrownBy(articulo::vender).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void noSeVendeRetiradoNiAnulado() { // caso 3 de la guía
        Articulo retirado = articuloEnTienda();
        retirado.retirar();
        assertThatThrownBy(retirado::vender).isInstanceOf(ReglaNegocioException.class);

        Articulo anulado = articuloEnTienda();
        anulado.anular();
        assertThatThrownBy(anulado::vender).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void vuelveATiendaSoloSiEstabaVendido() {
        Articulo articulo = articuloEnTienda();
        assertThatThrownBy(articulo::volverATienda).isInstanceOf(ReglaNegocioException.class);

        articulo.vender();
        articulo.volverATienda();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
    }

    @Test
    void retiradaTrasDevolucionSoloSiEstabaVendido() {
        Articulo articulo = articuloEnTienda();
        assertThatThrownBy(articulo::retirarTrasDevolucion).isInstanceOf(ReglaNegocioException.class);

        articulo.vender();
        articulo.retirarTrasDevolucion();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.RETIRADO);
    }

    @Test
    void retirarYReactivar() { // regla I3
        Articulo articulo = articuloEnTienda();
        assertThatThrownBy(articulo::reactivar).isInstanceOf(ReglaNegocioException.class);

        articulo.retirar();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.RETIRADO);
        articulo.reactivar();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
    }

    @Test
    void anuladoEsUnEstadoFinal() {
        Articulo articulo = articuloEnTienda();
        articulo.anular();
        assertThat(articulo.getEstado()).isEqualTo(EstadoArticulo.ANULADO);

        assertThatThrownBy(articulo::retirar).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(articulo::reactivar).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(articulo::anular).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void cambiarPrecioDevuelveElAnteriorYSoloEnTienda() { // regla I1
        Articulo articulo = articuloEnTienda();
        BigDecimal anterior = articulo.cambiarPrecio(new BigDecimal("19.90"));
        assertThat(anterior).isEqualByComparingTo("25.00");
        assertThat(articulo.getPrecioVenta()).isEqualByComparingTo("19.90");

        articulo.vender();
        assertThatThrownBy(() -> articulo.cambiarPrecio(BigDecimal.ONE)).isInstanceOf(ReglaNegocioException.class);
    }
}
