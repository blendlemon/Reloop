package es.reloop.compras;

import static es.reloop.DatosPrueba.compraCon;
import static es.reloop.DatosPrueba.usuario;
import static es.reloop.DatosPrueba.vendedor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.EstadoArticulo;
import org.junit.jupiter.api.Test;

/** Reglas de la compra (C1-C5), sin base de datos. */
class CompraTest {

    @Test
    void naceRegistradaYSumaElPrecioDeCompra() {
        Compra compra = compraCon(vendedor(), usuario(), 3);
        assertThat(compra.getEstado()).isEqualTo(EstadoCompra.REGISTRADA);
        assertThat(compra.getArticulos()).hasSize(3);
        assertThat(compra.getTotal()).isEqualByComparingTo("30.00");
    }

    @Test
    void anularConTodoEnTiendaAnulaCompraYArticulos() {
        Compra compra = compraCon(vendedor(), usuario(), 2);
        compra.anular("Error al registrar");

        assertThat(compra.getEstado()).isEqualTo(EstadoCompra.ANULADA);
        assertThat(compra.getMotivoAnulacion()).isEqualTo("Error al registrar");
        assertThat(compra.getArticulos()).allMatch(a -> a.getEstado() == EstadoArticulo.ANULADO);
    }

    @Test
    void noSeAnulaConAlgunArticuloVendido() { // caso 7 de la guía
        Compra compra = compraCon(vendedor(), usuario(), 2);
        compra.getArticulos().get(0).vender();

        assertThatThrownBy(() -> compra.anular("Error")).isInstanceOf(ReglaNegocioException.class);
        assertThat(compra.getEstado()).isEqualTo(EstadoCompra.REGISTRADA);
        // ningún artículo cambia: la comprobación va antes de tocar nada
        assertThat(compra.getArticulos().get(1).getEstado()).isEqualTo(EstadoArticulo.EN_TIENDA);
    }

    @Test
    void noSeAnulaDosVeces() {
        Compra compra = compraCon(vendedor(), usuario(), 1);
        compra.anular("Error");
        assertThatThrownBy(() -> compra.anular("Otra vez")).isInstanceOf(ReglaNegocioException.class);
    }
}
