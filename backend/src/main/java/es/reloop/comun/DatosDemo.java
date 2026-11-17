package es.reloop.comun;

import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.CompraDto;
import es.reloop.compras.CompraService;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.inventario.ArticuloDto;
import es.reloop.inventario.ArticuloService;
import es.reloop.inventario.Conservacion;
import es.reloop.seguridad.Usuario;
import es.reloop.ventas.LineaVentaRequest;
import es.reloop.ventas.MetodoPago;
import es.reloop.ventas.NuevaVentaRequest;
import es.reloop.ventas.VentaService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Datos de demostración (apartado 6.9). Se crean llamando a los servicios, no con SQL,
 * para que el libro registro, el historial y los contadores queden coherentes.
 */
@Component
public class DatosDemo {

    private static final VendedorRequest LUCIA = new VendedorRequest("Lucía", "Pérez Varela",
            TipoDocumento.DNI, "12345678Z", "Rúa Real 12, 36002 Pontevedra", "600111222");
    private static final VendedorRequest MARCO = new VendedorRequest("Marco", "Rossi",
            TipoDocumento.NIE, "X1234567L", "Avenida de Vigo 45, 36003 Pontevedra", null);
    private static final VendedorRequest EMMA = new VendedorRequest("Emma", "Schneider",
            TipoDocumento.PASAPORTE, "C4J7K2M91", "Calle Michelena 8, 36002 Pontevedra", "611222333");

    private final CompraService compras;
    private final ArticuloService articulos;
    private final VentaService ventas;

    /** Id de cada artículo por su descripción, para venderlo o cambiarle el precio después. */
    private final Map<String, Long> ids = new HashMap<>();

    public DatosDemo(CompraService compras, ArticuloService articulos, VentaService ventas) {
        this.compras = compras;
        this.articulos = articulos;
        this.ventas = ventas;
    }

    public void crear(Usuario admin, Usuario empleado) {
        ids.clear();

        // 15 compras de 3 vendedores (el vendedor se reutiliza por su documento: regla C2)
        comprar(empleado, LUCIA,
                articulo("PlayStation 4 Slim 500 GB", "Consolas", "Sony", "CUH-2216A", "MB123456789",
                        "Rayada en la tapa superior", Conservacion.BUENO, "80", "140"),
                articulo("Mando DualShock 4 negro", "Consolas", "Sony", "CUH-ZCT2E", null,
                        "Joystick izquierdo algo flojo", Conservacion.ACEPTABLE, "10", "25"));
        comprar(empleado, MARCO,
                articulo("iPhone 11 64 GB negro", "Móviles", "Apple", "A2221", "F2LZK1ABN72J",
                        "Batería al 84 %, pantalla sin marcas", Conservacion.MUY_BUENO, "150", "249"));
        comprar(empleado, EMMA,
                articulo("Guitarra eléctrica Squier Stratocaster", "Música", "Fender", "Affinity Series",
                        "ICS19012345", "Golpe en el cuerpo, cuerdas nuevas", Conservacion.BUENO, "90", "169"),
                articulo("Amplificador Frontman 10G", "Música", "Fender", "Frontman 10G", null,
                        null, Conservacion.MUY_BUENO, "25", "49"));
        comprar(empleado, LUCIA,
                articulo("Reloj G-Shock", "Relojes", "Casio", "GA-100", null,
                        "Correa nueva, cristal con un arañazo", Conservacion.BUENO, "30", "59"));
        comprar(admin, MARCO,
                articulo("Portátil ThinkPad T480 14\"", "Informática", "Lenovo", "T480", "PF1ABCDE",
                        "i5-8350U, 16 GB RAM, SSD 256 GB; teclado español", Conservacion.BUENO, "180", "299"));
        comprar(empleado, EMMA,
                articulo("Chaqueta vaquera vintage", "Ropa", "Levi's", "Trucker 70506", null,
                        "Talla M, años 80, desgaste en los puños", Conservacion.BUENO, "20", "55"));
        comprar(empleado, LUCIA,
                articulo("Samsung Galaxy S20 128 GB", "Móviles", "Samsung", "SM-G980F", "R58N1234ABC",
                        "Pantalla con microarañazos, sin cargador", Conservacion.ACEPTABLE, "110", "189"));
        comprar(empleado, MARCO,
                articulo("Nintendo Switch con Joy-Con", "Consolas", "Nintendo", "HAC-001(-01)", "XAW10012345678",
                        "Incluye base y cargador", Conservacion.MUY_BUENO, "140", "229"),
                articulo("Juego Zelda: Breath of the Wild", "Consolas", "Nintendo", null, null,
                        "Caja original con manual", Conservacion.COMO_NUEVO, "20", "39"));
        comprar(empleado, EMMA,
                articulo("Cámara réflex EOS 600D con objetivo 18-55", "Fotografía", "Canon", "EOS 600D",
                        "123052012345", "14.000 disparos, con bolsa y dos baterías", Conservacion.MUY_BUENO,
                        "130", "229"));
        comprar(admin, LUCIA,
                articulo("iPad 9.ª generación 64 GB", "Informática", "Apple", "A2602", "DMPXK2ABQ1GC",
                        "Con funda tipo libro", Conservacion.COMO_NUEVO, "190", "289"));
        comprar(empleado, MARCO,
                articulo("Bicicleta de montaña MX 27\"", "Deporte", "Orbea", "MX 50", "WOR123456",
                        "Talla M, frenos de disco revisados", Conservacion.BUENO, "120", "219"));
        comprar(empleado, EMMA,
                articulo("Lote de 5 libros de Harry Potter", "Libros", "Salamandra", null, null,
                        "Tomos 1 a 5, tapa blanda, alguna esquina doblada", Conservacion.BUENO, "8", "25"));
        comprar(empleado, LUCIA,
                articulo("Auriculares inalámbricos WH-1000XM3", "Audio", "Sony", "WH-1000XM3", "5512345",
                        "Almohadillas cambiadas", Conservacion.MUY_BUENO, "70", "129"));
        comprar(empleado, MARCO,
                articulo("Taladro percutor PSB 500 RE", "Herramientas", "Bosch", "PSB 500 RE", null,
                        "Con maletín y juego de brocas", Conservacion.BUENO, "18", "39"));
        comprar(admin, EMMA,
                articulo("Tocadiscos AT-LP60X", "Audio", "Audio-Technica", "AT-LP60X", "2034567",
                        "Aguja nueva", Conservacion.MUY_BUENO, "50", "99"));

        // Un artículo con varios cambios de precio (regla I1: el historial guarda anterior y nuevo)
        Long portatil = ids.get("Portátil ThinkPad T480 14\"");
        articulos.cambiarPrecio(portatil, new BigDecimal("279.00"), empleado);
        articulos.cambiarPrecio(portatil, new BigDecimal("259.00"), empleado);
        articulos.cambiarPrecio(portatil, new BigDecimal("239.00"), admin);

        // 3 ventas: al PVP, con descuento (V3) y con dos artículos
        vender(empleado, MetodoPago.EFECTIVO, linea("Reloj G-Shock", null));
        vender(empleado, MetodoPago.TARJETA, linea("iPhone 11 64 GB negro", "229.00"));
        vender(admin, MetodoPago.EFECTIVO,
                linea("PlayStation 4 Slim 500 GB", null), linea("Mando DualShock 4 negro", "20.00"));
    }

    private void comprar(Usuario usuario, VendedorRequest vendedor, ArticuloRequest... lista) {
        CompraDto compra = compras.registrar(new NuevaCompraRequest(vendedor, List.of(lista)), usuario);
        for (ArticuloDto a : compra.articulos()) {
            ids.put(a.descripcion(), a.id());
        }
    }

    private void vender(Usuario usuario, MetodoPago metodoPago, LineaVentaRequest... lineas) {
        ventas.vender(new NuevaVentaRequest(metodoPago, List.of(lineas)), usuario);
    }

    private LineaVentaRequest linea(String descripcion, String precio) {
        return new LineaVentaRequest(ids.get(descripcion), precio == null ? null : new BigDecimal(precio));
    }

    private static ArticuloRequest articulo(String descripcion, String categoria, String marca, String modelo,
            String numeroSerie, String rasgos, Conservacion conservacion, String precioCompra, String precioVenta) {
        return new ArticuloRequest(descripcion, categoria, marca, modelo, numeroSerie, rasgos, conservacion,
                new BigDecimal(precioCompra), new BigDecimal(precioVenta));
    }
}
