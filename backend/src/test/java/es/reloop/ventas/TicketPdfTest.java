package es.reloop.ventas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.DatosPrueba;
import es.reloop.TestcontainersConfiguration;
import es.reloop.compras.Compra;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.VendedorRepository;
import es.reloop.comun.NoEncontradoException;
import es.reloop.inventario.Articulo;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class TicketPdfTest {

    @Autowired TicketPdf ticketPdf;
    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;
    @Autowired VentaRepository ventas;
    @Autowired EntityManager em;

    @Test
    void generaUnPdfConLasLineasDeLaVenta() {
        Usuario usuario = usuarios.save(DatosPrueba.usuario());
        Compra compra = compras.save(DatosPrueba.compraCon(vendedores.save(DatosPrueba.vendedor()), usuario, 2));
        Venta venta = new Venta("T-" + DatosPrueba.unico(), usuario, MetodoPago.EFECTIVO);
        for (Articulo a : compra.getArticulos()) {
            venta.anadirLinea(a, a.getPrecioVenta());
        }
        ventas.save(venta);
        em.flush();
        em.clear(); // el ticket se genera leyendo de la base de datos, como en la API

        byte[] pdf = ticketPdf.ticket(venta.getId());

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(500);
    }

    @Test
    void unaVentaQueNoExisteDa404() {
        assertThatThrownBy(() -> ticketPdf.ticket(-1L)).isInstanceOf(NoEncontradoException.class);
    }
}
