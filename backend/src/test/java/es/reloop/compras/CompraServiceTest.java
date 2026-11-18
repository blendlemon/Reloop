package es.reloop.compras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.ArticuloDto;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.Conservacion;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.libro.EntradaLibroRepository;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** Reglas C1-C5 y L1 a través del servicio, contra PostgreSQL. Cada prueba se deshace al terminar. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class CompraServiceTest {

    @Autowired CompraService servicio;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired ArticuloRepository articulos;
    @Autowired EntradaLibroRepository libro;
    @Autowired MovimientoRepository movimientos;
    @Autowired EntityManager em;

    Usuario usuario;

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(DatosPrueba.usuario());
    }

    private static VendedorRequest vendedor(String documento) {
        return new VendedorRequest("Luis", "García López", TipoDocumento.DNI, documento, "C/ Mayor 1", null);
    }

    private static ArticuloRequest articulo(String descripcion) {
        return new ArticuloRequest(descripcion, "Electrónica", "Sony", "PS4", "SN-123", "Arañazo lateral",
                Conservacion.BUENO, new BigDecimal("40.00"), new BigDecimal("90.00"));
    }

    private CompraDto registrar(String documento, int n) {
        List<ArticuloRequest> lista = java.util.stream.IntStream.rangeClosed(1, n)
                .mapToObj(i -> articulo("Consola " + i)).toList();
        return servicio.registrar(new NuevaCompraRequest(vendedor(documento), lista), usuario);
    }

    private void releer() {
        em.flush();
        em.clear();
    }

    @Test
    void registrarCreaArticulosEntradasDelLibroConsecutivasYMovimientos() { // casos 1 y C3
        CompraDto compra = registrar(DatosPrueba.unico(), 3);
        releer();

        assertThat(compra.total()).isEqualByComparingTo("120.00");
        assertThat(compra.articulos()).hasSize(3).allMatch(a -> a.estado() == EstadoArticulo.EN_TIENDA);
        ArticuloDto primero = compra.articulos().get(0);
        assertThat(primero.marca()).isEqualTo("Sony"); // los datos opcionales se guardan
        assertThat(primero.numeroSerie()).isEqualTo("SN-123");
        assertThat(compra.articulos()).allMatch(a -> a.numeroLibro() != null); // la respuesta trae el número del libro

        List<Long> numeros = compra.articulos().stream()
                .map(a -> libro.findByArticuloId(a.id()).orElseThrow().getNumero()).toList();
        assertThat(numeros).containsExactly(numeros.get(0), numeros.get(0) + 1, numeros.get(0) + 2);

        assertThat(movimientos.findByArticuloIdOrderByFechaHoraAsc(primero.id()))
                .extracting(Movimiento::getTipo).containsExactly(TipoMovimiento.ALTA);
    }

    @Test
    void reutilizaElVendedorSiYaExiste() { // C2
        String documento = DatosPrueba.unico();
        CompraDto primera = registrar(documento, 1);
        CompraDto segunda = registrar(documento, 1);

        assertThat(segunda.vendedor().id()).isEqualTo(primera.vendedor().id());
        assertThat(servicio.buscarVendedor(documento).id()).isEqualTo(primera.vendedor().id());
    }

    @Test
    void buscarUnVendedorQueNoExisteDa404() {
        assertThatThrownBy(() -> servicio.buscarVendedor("NO-EXISTE")).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void anularMarcaCompraArticulosYLibro() { // C5
        CompraDto compra = registrar(DatosPrueba.unico(), 2);
        releer();
        java.util.Map<Long, Long> numerosAntes = new java.util.HashMap<>();
        compra.articulos().forEach(a -> numerosAntes.put(a.id(), libro.findByArticuloId(a.id()).orElseThrow().getNumero()));
        long entradasAntes = libro.count();

        CompraDto anulada = servicio.anular(compra.id(), "Datos del vendedor erróneos", usuario);
        releer();

        assertThat(anulada.estado()).isEqualTo(EstadoCompra.ANULADA);
        assertThat(libro.count()).isEqualTo(entradasAntes); // no se borra ninguna entrada
        for (ArticuloDto a : compra.articulos()) {
            assertThat(articulos.findById(a.id()).orElseThrow().getEstado()).isEqualTo(EstadoArticulo.ANULADO);
            EntradaLibro entrada = libro.findByArticuloId(a.id()).orElseThrow();
            assertThat(entrada.getNumero()).isEqualTo(numerosAntes.get(a.id())); // el número se conserva
            assertThat(entrada.isAnulada()).isTrue();
            assertThat(entrada.getObservaciones()).contains("Datos del vendedor erróneos");
            assertThat(movimientos.findByArticuloIdOrderByFechaHoraAsc(a.id()))
                    .extracting(Movimiento::getTipo)
                    .containsExactly(TipoMovimiento.ALTA, TipoMovimiento.ANULACION_COMPRA);
        }
    }

    @Test
    void noSeAnulaUnaCompraConUnArticuloVendido() { // caso 7 de la guía
        CompraDto compra = registrar(DatosPrueba.unico(), 2);
        articulos.findById(compra.articulos().get(0).id()).orElseThrow().vender();

        assertThatThrownBy(() -> servicio.anular(compra.id(), "Error", usuario))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void anularUnaCompraQueNoExisteDa404() {
        assertThatThrownBy(() -> servicio.anular(-1L, "Error", usuario)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void listarDevuelveLaMasRecienteLaPrimera() {
        registrar(DatosPrueba.unico(), 1);
        CompraDto ultima = registrar(DatosPrueba.unico(), 1);
        releer();

        Pagina<CompraDto> pagina = servicio.listar(0);
        assertThat(pagina.pagina()).isZero();
        assertThat(pagina.total()).isGreaterThanOrEqualTo(2);
        assertThat(pagina.contenido().get(0).id()).isEqualTo(ultima.id());
    }
}
