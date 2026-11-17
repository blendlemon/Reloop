package es.reloop.compras;

import es.reloop.libro.EntradaLibroRepository;
import es.reloop.inventario.MovimientoRepository;
import es.reloop.comun.Contador;
import es.reloop.comun.NoEncontradoException;
import es.reloop.comun.Pagina;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.Movimiento;
import es.reloop.inventario.TipoMovimiento;
import es.reloop.libro.EntradaLibro;
import es.reloop.seguridad.Usuario;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompraService {

    private final CompraRepository compras;
    private final VendedorRepository vendedores;
    private final EntradaLibroRepository libro;
    private final MovimientoRepository movimientos;
    private final Contador contador;


    // Spring usa este constructor para inyectar las dependencias
    public CompraService(CompraRepository compras, VendedorRepository vendedores, EntradaLibroRepository libro,
            MovimientoRepository movimientos, Contador contador) {
        this.compras = compras;
        this.vendedores = vendedores;
        this.libro = libro;
        this.movimientos = movimientos;
        this.contador = contador;
    }

    
    @Transactional
    public CompraDto registrar(NuevaCompraRequest req, Usuario usuario) {
        Vendedor vendedor = vendedores.findByNumeroDocumento(req.vendedor().numeroDocumento())
                .orElseGet(() -> {
                    VendedorRequest v = req.vendedor();
                    return vendedores.save(new Vendedor(v.nombre(), v.apellidos(), v.tipoDocumento(),
                            v.numeroDocumento(), v.domicilio(), v.telefono()));
                });

        Compra compra = new Compra(vendedor, usuario);
        for (ArticuloRequest a : req.articulos()) { // cada artículo nace EN_TIENDA
            compra.anadirArticulo(new Articulo(compra, a.descripcion(), a.categoria(), a.marca(),
                    a.modelo(), a.numeroSerie(), a.rasgos(), a.conservacion(),
                    a.precioCompra(), a.precioVenta())); // y suma su precio al total
        }
        compras.save(compra); // la cascada guarda también los artículos

        for (Articulo articulo : compra.getArticulos()) {
            long numero = contador.siguiente("LIBRO");
            libro.save(new EntradaLibro(numero, compra.getFechaHora(), articulo));
            movimientos.save(new Movimiento(articulo, TipoMovimiento.ALTA, usuario,
                    "Compra %d · entrada del libro nº %d".formatted(compra.getId(), numero)));
        }
        return CompraDto.desde(compra);
    }

    /** Regla C5: solo si todos los artículos siguen EN_TIENDA. El número del libro no se reutiliza. */
    @Transactional
    public CompraDto anular(Long id, String motivo, Usuario usuario) {
        Compra compra = compras.findById(id)
                .orElseThrow(() -> new NoEncontradoException("Compra " + id));
        compra.anular(motivo); // si algún artículo no está EN_TIENDA lanza ReglaNegocioException (409)

        for (Articulo articulo : compra.getArticulos()) {
            libro.findByArticuloId(articulo.getId())
                    .ifPresent(entrada -> entrada.anular(motivo));
            movimientos.save(new Movimiento(articulo, TipoMovimiento.ANULACION_COMPRA, usuario,
                    "Compra %d anulada: %s".formatted(compra.getId(), motivo)));
        }
        return CompraDto.desde(compra);
    }

    /** GET /api/compras?pagina=0: de la más reciente a la más antigua, 20 por página. */
    @Transactional(readOnly = true)
    public Pagina<CompraDto> listar(int pagina) {
        return Pagina.desde(compras
                .findAll(PageRequest.of(pagina, 20, Sort.by("fechaHora").descending()))
                .map(CompraDto::desde));
    }

    /** GET /api/vendedores?documento=…: para autocompletar el formulario de compra (regla C2). */
    @Transactional(readOnly = true)
    public VendedorDto buscarVendedor(String numeroDocumento) {
        return vendedores.findByNumeroDocumento(numeroDocumento)
                .map(VendedorDto::desde)
                .orElseThrow(() -> new NoEncontradoException("Vendedor con documento " + numeroDocumento));
    }
}