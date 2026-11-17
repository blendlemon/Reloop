package es.reloop.comun;

import static org.assertj.core.api.Assertions.assertThat;

import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.libro.EntradaLibroRepository;
import es.reloop.ventas.VentaRepository;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * Con reloop.demo.datos=true la aplicación arranca con la demo cargada. Al tener otras propiedades,
 * este contexto es distinto del de las demás pruebas y su PostgreSQL empieza vacío, como tras
 * «docker compose down -v».
 */
@SpringBootTest(properties = "reloop.demo.datos=true")
@Import(TestcontainersConfiguration.class)
@Transactional
class DatosDemoTest {

    @Autowired DatosIniciales datosIniciales;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;
    @Autowired ArticuloRepository articulos;
    @Autowired EntradaLibroRepository libro;
    @Autowired VentaRepository ventas;
    @Autowired MovimientoRepository movimientos;

    @Test
    void creaVendedoresComprasYVentas() {
        assertThat(vendedores.count()).isEqualTo(3);
        assertThat(compras.count()).isEqualTo(15);
        assertThat(ventas.count()).isEqualTo(3);
    }

    @Test
    void elLibroTieneUnaEntradaPorArticuloSinHuecos() {
        List<Long> numeros = libro.findAll().stream().map(EntradaLibro::getNumero).sorted().toList();
        assertThat(numeros).hasSize((int) articulos.count())
                .containsExactlyElementsOf(LongStream.rangeClosed(1, numeros.size()).boxed().toList());
    }

    @Test
    void cadaArticuloTieneSuAltaYLosVendidosSuVenta() {
        List<Articulo> todos = articulos.findAll();
        assertThat(todos).filteredOn(a -> a.getEstado() == EstadoArticulo.VENDIDO).hasSize(4);
        assertThat(todos).filteredOn(a -> a.getEstado() != EstadoArticulo.VENDIDO)
                .allMatch(a -> a.getEstado() == EstadoArticulo.EN_TIENDA);
        for (Articulo a : todos) {
            var tipos = movimientos.findByArticuloIdOrderByFechaHoraAsc(a.getId()).stream()
                    .map(m -> m.getTipo()).toList();
            assertThat(tipos.get(0)).isEqualTo(TipoMovimiento.ALTA);
            assertThat(tipos.contains(TipoMovimiento.VENTA)).isEqualTo(a.getEstado() == EstadoArticulo.VENDIDO);
        }
    }

    @Test
    void unArticuloTieneVariosCambiosDePrecio() {
        assertThat(articulos.findAll()).anySatisfy(a -> assertThat(
                movimientos.findByArticuloIdOrderByFechaHoraAsc(a.getId()).stream()
                        .filter(m -> m.getTipo() == TipoMovimiento.CAMBIO_PRECIO).count())
                .isGreaterThanOrEqualTo(3));
    }

    @Test
    void volverAArrancarNoDuplicaNada() throws Exception {
        datosIniciales.run();
        assertThat(compras.count()).isEqualTo(15);
        assertThat(ventas.count()).isEqualTo(3);
    }
}
