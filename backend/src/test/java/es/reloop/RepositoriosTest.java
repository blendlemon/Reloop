package es.reloop;

import static es.reloop.DatosPrueba.compraCon;
import static es.reloop.DatosPrueba.unico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import es.reloop.compras.Compra;
import es.reloop.compras.CompraDto;
import es.reloop.compras.CompraRepository;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.Vendedor;
import es.reloop.compras.VendedorRepository;
import es.reloop.comun.Contador;
import es.reloop.comun.Pagina;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.ArticuloDto;
import es.reloop.inventario.ArticuloRepository;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.libro.EntradaLibroDto;
import es.reloop.libro.EntradaLibroRepository;
import es.reloop.seguridad.Usuario;
import es.reloop.seguridad.UsuarioRepository;
import es.reloop.ventas.DestinoDevolucion;
import es.reloop.ventas.Devolucion;
import es.reloop.ventas.DevolucionRepository;
import es.reloop.ventas.LineaVenta;
import es.reloop.ventas.LineaVentaRepository;
import es.reloop.ventas.MetodoPago;
import es.reloop.ventas.Venta;
import es.reloop.ventas.VentaDto;
import es.reloop.ventas.VentaRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repositorios, cascadas y DTO contra un PostgreSQL real (Testcontainers) con el esquema de Flyway.
 * Cada prueba se deshace al terminar.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class RepositoriosTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired VendedorRepository vendedores;
    @Autowired CompraRepository compras;
    @Autowired ArticuloRepository articulos;
    @Autowired MovimientoRepository movimientos;
    @Autowired EntradaLibroRepository libro;
    @Autowired VentaRepository ventas;
    @Autowired LineaVentaRepository lineas;
    @Autowired DevolucionRepository devoluciones;
    @Autowired Contador contador;
    @Autowired EntityManager em;

    Usuario usuario;
    Vendedor vendedor;

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(DatosPrueba.usuario());
        vendedor = vendedores.save(DatosPrueba.vendedor());
    }

    /** Escribe en la base de datos y vacía la caché de JPA: lo siguiente se lee de PostgreSQL. */
    private void releerDeLaBaseDeDatos() {
        em.flush();
        em.clear();
    }

    private Compra compraGuardada(int articulos) {
        return compras.save(compraCon(vendedor, usuario, articulos));
    }

    @Test
    void buscaUsuarioPorEmail() {
        assertThat(usuarios.findByEmail(usuario.getEmail())).get()
                .extracting(Usuario::getId).isEqualTo(usuario.getId());
        assertThat(usuarios.findByEmail("nadie@reloop.es")).isEmpty();
    }

    @Test
    void buscaVendedorPorDocumento() { // C2
        assertThat(vendedores.findByNumeroDocumento(vendedor.getNumeroDocumento())).get()
                .extracting(Vendedor::getId).isEqualTo(vendedor.getId());
        assertThat(vendedores.findByNumeroDocumento("NO-EXISTE")).isEmpty();
    }

    @Test
    void laBaseDeDatosRechazaUnDocumentoRepetido() {
        Vendedor repetido = new Vendedor("Otro", "Distinto", TipoDocumento.DNI,
                vendedor.getNumeroDocumento(), "C/ Sol 2", null);
        assertThatThrownBy(() -> vendedores.saveAndFlush(repetido))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void laCompraGuardaSusArticulosEnCascada() { // C4
        Compra compra = compraGuardada(3);
        releerDeLaBaseDeDatos();

        Compra leida = compras.findById(compra.getId()).orElseThrow();
        assertThat(leida.getArticulos()).hasSize(3)
                .allMatch(a -> a.getId() != null && a.getEstado() == EstadoArticulo.EN_TIENDA);
        assertThat(leida.getTotal()).isEqualByComparingTo("30.00");
    }

    @Test
    void libroRegistroConNumerosConsecutivos() { // caso 1 de la guía (L1)
        Compra compra = compraGuardada(3);
        for (Articulo a : compra.getArticulos()) {
            libro.save(new EntradaLibro(contador.siguiente("LIBRO"), compra.getFechaHora(), a));
        }
        releerDeLaBaseDeDatos();

        List<EntradaLibro> entradas = libro.findByFechaHoraBetweenOrderByNumeroAsc(
                        compra.getFechaHora().minusSeconds(1), compra.getFechaHora().plusSeconds(1))
                .stream().filter(e -> e.getArticulo().getCompra().getId().equals(compra.getId()))
                .toList();
        assertThat(entradas).hasSize(3);
        long primero = entradas.get(0).getNumero();
        assertThat(entradas).extracting(EntradaLibro::getNumero).containsExactly(primero, primero + 1, primero + 2);

        Long articuloId = compra.getArticulos().get(0).getId();
        EntradaLibroDto dto = EntradaLibroDto.desde(libro.findByArticuloId(articuloId).orElseThrow());
        assertThat(dto.vendedor()).isEqualTo("Luis García López");
        assertThat(dto.numeroDocumento()).isEqualTo(vendedor.getNumeroDocumento());
        assertThat(dto.precioPagado()).isEqualByComparingTo("10.00");
        assertThat(dto.anulada()).isFalse();
    }

    @Test
    void historialDelArticuloEnOrden() {
        Articulo articulo = compraGuardada(1).getArticulos().get(0);
        movimientos.save(new Movimiento(articulo, TipoMovimiento.ALTA, usuario, "Compra"));
        movimientos.save(new Movimiento(articulo, TipoMovimiento.CAMBIO_PRECIO, usuario, "25,00 → 19,90"));
        releerDeLaBaseDeDatos();

        assertThat(movimientos.findByArticuloIdOrderByFechaHoraAsc(articulo.getId()))
                .extracting(Movimiento::getTipo)
                .containsExactly(TipoMovimiento.ALTA, TipoMovimiento.CAMBIO_PRECIO);
    }

    @Test
    void filtraElInventarioConSpecificationYPagina() {
        Compra compra = compraGuardada(3);
        compra.getArticulos().get(0).vender(); // se guarda solo al hacer flush (dirty checking)
        releerDeLaBaseDeDatos();

        Specification<Articulo> enTiendaDeEstaCompra = (root, query, cb) -> cb.and(
                cb.equal(root.get("estado"), EstadoArticulo.EN_TIENDA),
                cb.equal(root.get("compra").get("id"), compra.getId()));
        Page<Articulo> pagina = articulos.findAll(enTiendaDeEstaCompra,
                PageRequest.of(0, 20, Sort.by("fechaAlta").descending()));

        Pagina<ArticuloDto> dto = Pagina.desde(pagina.map(ArticuloDto::desde));
        assertThat(dto.total()).isEqualTo(2);
        assertThat(dto.contenido()).allMatch(a -> a.compraId().equals(compra.getId()));
    }

    @Test
    void compraDtoSeConstruyeLeyendoRelacionesPerezosas() {
        Compra compra = compraGuardada(2);
        releerDeLaBaseDeDatos();

        CompraDto dto = CompraDto.desde(compras.findById(compra.getId()).orElseThrow());
        assertThat(dto.vendedor().numeroDocumento()).isEqualTo(vendedor.getNumeroDocumento());
        assertThat(dto.usuario()).isEqualTo("Ana Pérez");
        assertThat(dto.articulos()).hasSize(2);
    }

    @Test
    void ventaConLineasYDevolucion() {
        Compra compra = compraGuardada(2);
        Articulo a = compra.getArticulos().get(0);
        Articulo b = compra.getArticulos().get(1);
        Venta venta = new Venta("T-" + unico(), usuario, MetodoPago.TARJETA);
        venta.anadirLinea(a, a.getPrecioVenta());
        LineaVenta lineaB = venta.anadirLinea(b, new BigDecimal("20.00"));
        ventas.save(venta); // la cascada guarda también las líneas
        releerDeLaBaseDeDatos();

        // La línea solo se encuentra con la venta a la que pertenece
        assertThat(lineas.findByIdAndVentaId(lineaB.getId(), venta.getId() + 999)).isEmpty();
        LineaVenta linea = lineas.findByIdAndVentaId(lineaB.getId(), venta.getId()).orElseThrow();

        devoluciones.save(new Devolucion(linea, usuario, "No enciende", DestinoDevolucion.RETIRADO));
        releerDeLaBaseDeDatos();

        VentaDto dto = VentaDto.desde(ventas.findById(venta.getId()).orElseThrow());
        assertThat(dto.total()).isEqualByComparingTo("45.00");
        assertThat(dto.lineas()).hasSize(2);
        assertThat(dto.lineas()).filteredOn(l -> l.devolucion() != null).singleElement()
                .satisfies(l -> assertThat(l.devolucion().importe()).isEqualByComparingTo("20.00"));
        assertThat(articulos.findById(a.getId()).orElseThrow().getEstado()).isEqualTo(EstadoArticulo.VENDIDO);
        assertThat(articulos.findById(b.getId()).orElseThrow().getEstado()).isEqualTo(EstadoArticulo.RETIRADO);
    }
}
