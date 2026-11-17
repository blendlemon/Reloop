package es.reloop;

import static es.reloop.DatosPrueba.compraCon;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.compras.Compra;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.comun.Contador;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import es.reloop.ventas.LineaVentaRequest;
import es.reloop.ventas.MetodoPago;
import es.reloop.ventas.NuevaVentaRequest;
import es.reloop.ventas.VentaService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pruebas que necesitan confirmar o deshacer transacciones de verdad, así que esta clase
 * NO es @Transactional: cada paso abre su propia transacción con TransactionTemplate.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ContadorYConcurrenciaTest {

    @Autowired Contador contador;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transacciones;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;
    @Autowired ArticuloRepository articulos;
    @Autowired VentaService ventas;

    private TransactionTemplate transaccion() {
        return new TransactionTemplate(transacciones);
    }

    private long valorDelContador(String nombre) {
        return jdbc.queryForObject("SELECT valor FROM contador WHERE nombre = ?", Long.class, nombre);
    }

    @Test
    void unaVentaConUnArticuloNoDisponibleNoVendeNinguno() { // caso 4 de la guía (V2)
        Usuario usuario = transaccion().execute(e -> usuarios.save(DatosPrueba.usuario()));
        List<Long> ids = transaccion().execute(e -> {
            Compra compra = compras.save(compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 2));
            compra.getArticulos().get(1).retirar(); // el segundo no está disponible
            return compra.getArticulos().stream().map(Articulo::getId).toList();
        });
        long ticketAntes = valorDelContador("TICKET");

        assertThatThrownBy(() -> ventas.vender(new NuevaVentaRequest(MetodoPago.EFECTIVO, List.of(
                new LineaVentaRequest(ids.get(0), null),
                new LineaVentaRequest(ids.get(1), null))), usuario))
                .isInstanceOf(ReglaNegocioException.class);

        // El primero ya se había marcado VENDIDO en memoria, pero el rollback lo deshace todo
        EstadoArticulo primero = transaccion().execute(e -> articulos.findById(ids.get(0)).orElseThrow().getEstado());
        assertThat(primero).isEqualTo(EstadoArticulo.EN_TIENDA);
        assertThat(valorDelContador("TICKET")).isEqualTo(ticketAntes); // sin huecos en los tickets
    }

    @Test
    void siLaTransaccionSeDeshaceElContadorNoAvanza() { // caso 2 de la guía (L1: sin huecos)
        long antes = valorDelContador("LIBRO");

        assertThatThrownBy(() -> transaccion().executeWithoutResult(estado -> {
            contador.siguiente("LIBRO");
            throw new ReglaNegocioException("La compra falla después de pedir el número");
        })).isInstanceOf(ReglaNegocioException.class);

        assertThat(valorDelContador("LIBRO")).isEqualTo(antes);
        long siguiente = transaccion().execute(estado -> contador.siguiente("LIBRO"));
        assertThat(siguiente).isEqualTo(antes + 1);
    }

    @Test
    void elContadorDeTicketsEsIndependienteDelDelLibro() {
        long libro = valorDelContador("LIBRO");
        long ticket = transaccion().execute(estado -> contador.siguiente("TICKET"));

        assertThat(valorDelContador("TICKET")).isEqualTo(ticket);
        assertThat(valorDelContador("LIBRO")).isEqualTo(libro);
    }

    @Test
    void dosVentasALaVezDelMismoArticuloLaSegundaFalla() { // V5: bloqueo optimista con @Version
        Long articuloId = transaccion().execute(estado -> {
            Compra compra = compras.save(compraCon(vendedores.save(DatosPrueba.vendedor()),
                    usuarios.save(DatosPrueba.usuario()), 1));
            return compra.getArticulos().get(0).getId();
        });

        TransactionTemplate otraPersona = transaccion();
        otraPersona.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> transaccion().executeWithoutResult(estado -> {
            Articulo leidoPorMi = articulos.findById(articuloId).orElseThrow(); // versión 0, EN_TIENDA
            // Mientras tanto, otra persona lo vende y confirma (versión 1)
            otraPersona.executeWithoutResult(e -> articulos.findById(articuloId).orElseThrow().vender());
            leidoPorMi.vender(); // en memoria aún está EN_TIENDA: falla al confirmar
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        Articulo finalmente = transaccion().execute(estado -> articulos.findById(articuloId).orElseThrow());
        assertThat(finalmente.getEstado()).isEqualTo(EstadoArticulo.VENDIDO);
        assertThat(finalmente.getVersion()).isEqualTo(1L);
    }
}
