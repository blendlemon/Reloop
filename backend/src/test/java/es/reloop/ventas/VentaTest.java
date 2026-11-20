package es.reloop.ventas;

import static es.reloop.DatosPrueba.articuloEnTienda;
import static es.reloop.DatosPrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.EstadoArticulo;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Reglas de venta, devolución y anulación (V1-V3, D1-D2), sin base de datos. */
class VentaTest {

    private Venta nuevaVenta() {
        return new Venta("T2026-000001", usuario(), MetodoPago.EFECTIVO);
    }

    @Test
    void anadirLineaVendeElArticuloYSumaElTotal() {
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        Articulo b = articuloEnTienda();
        venta.anadirLinea(a, a.getPrecioVenta());
        venta.anadirLinea(b, new BigDecimal("20.00")); // V3: rebaja en el momento

        assertThat(venta.getEstado()).isEqualTo(EstadoVenta.COMPLETADA);
        assertThat(venta.getLineas()).hasSize(2);
        assertThat(venta.getTotal()).isEqualByComparingTo("45.00");
        assertThat(a.getEstado()).isEqualTo(EstadoArticulo.VENDIDO);
        assertThat(b.getEstado()).isEqualTo(EstadoArticulo.VENDIDO);
    }

    @Test
    void noAdmiteElMismoArticuloDosVeces() { // V1
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        venta.anadirLinea(a, a.getPrecioVenta());
        assertThatThrownBy(() -> venta.anadirLinea(a, a.getPrecioVenta())).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void noVendeUnArticuloQueNoEstaEnTienda() { // V2
        Articulo retirado = articuloEnTienda();
        retirado.retirar();
        assertThatThrownBy(() -> nuevaVenta().anadirLinea(retirado, BigDecimal.TEN))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void anulacionDelMismoDiaDevuelveLosArticulosATienda() { // regla D2
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        venta.anadirLinea(a, a.getPrecioVenta());

        venta.anular("Precio equivocado");

        assertThat(venta.getEstado()).isEqualTo(EstadoVenta.ANULADA);
        assertThat(venta.getMotivoAnulacion()).isEqualTo("Precio equivocado");
        assertThat(a.getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
        assertThatThrownBy(() -> venta.anular("Otra vez")).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void devolucionAptaVuelveATiendaYNoAptaSeRetira() { // D1
        Venta venta = nuevaVenta();
        Articulo apto = articuloEnTienda();
        Articulo roto = articuloEnTienda();
        LineaVenta l1 = venta.anadirLinea(apto, new BigDecimal("25.00"));
        LineaVenta l2 = venta.anadirLinea(roto, new BigDecimal("18.00"));

        Devolucion d1 = new Devolucion(l1, usuario(), "No le gusta", DestinoDevolucion.EN_TIENDA);
        Devolucion d2 = new Devolucion(l2, usuario(), "No enciende", DestinoDevolucion.RETIRADO);

        assertThat(apto.getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
        assertThat(roto.getEstado()).isEqualTo(EstadoArticulo.RETIRADO);
        assertThat(d2.getImporte()).isEqualByComparingTo("18.00"); // importe = precio de la línea
        assertThat(l1.tieneDevolucion()).isTrue();
        assertThat(d1.getLineaVenta()).isSameAs(l1);
    }

    @Test
    void unaLineaNoSeDevuelveDosVeces() { // regla D1: una sola vez por línea
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        LineaVenta linea = venta.anadirLinea(a, a.getPrecioVenta());
        new Devolucion(linea, usuario(), "Defecto", DestinoDevolucion.RETIRADO);

        assertThatThrownBy(() -> new Devolucion(linea, usuario(), "Otra vez", DestinoDevolucion.EN_TIENDA))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void noSeDevuelveDeUnaVentaAnulada() {
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        LineaVenta linea = venta.anadirLinea(a, a.getPrecioVenta());
        venta.anular("Error");

        assertThatThrownBy(() -> new Devolucion(linea, usuario(), "Defecto", DestinoDevolucion.EN_TIENDA))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void noSeAnulaUnaVentaConDevoluciones() { // D2
        Venta venta = nuevaVenta();
        Articulo a = articuloEnTienda();
        LineaVenta linea = venta.anadirLinea(a, a.getPrecioVenta());
        new Devolucion(linea, usuario(), "Defecto", DestinoDevolucion.RETIRADO);

        assertThatThrownBy(() -> venta.anular("Error")).isInstanceOf(ReglaNegocioException.class);
        assertThat(venta.getEstado()).isEqualTo(EstadoVenta.COMPLETADA);
    }
}
