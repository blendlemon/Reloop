package es.reloop;

import es.reloop.compras.Compra;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.Vendedor;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.Conservacion;
import es.reloop.seguridad.Rol;
import es.reloop.seguridad.Usuario;
import java.math.BigDecimal;
import java.util.UUID;

/** Objetos de prueba. Email y documento son únicos para no chocar con los UNIQUE de la base de datos. */
public final class DatosPrueba {

    private DatosPrueba() {
    }

    public static String unico() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public static Usuario usuario() {
        return new Usuario("Ana Pérez", "ana-" + unico() + "@reloop.es", "hash-bcrypt", Rol.EMPLEADO);
    }

    public static Vendedor vendedor() {
        return new Vendedor("Luis", "García López", TipoDocumento.DNI, unico(), "C/ Mayor 1, Madrid", null);
    }

    /** Compra con n artículos EN_TIENDA: precio de compra 10,00 y de venta 25,00 cada uno. */
    public static Compra compraCon(Vendedor vendedor, Usuario usuario, int n) {
        Compra compra = new Compra(vendedor, usuario);
        for (int i = 1; i <= n; i++) {
            compra.anadirArticulo(new Articulo(compra, "Artículo " + i, "Electrónica",
                    null, null, null, null, Conservacion.BUENO,
                    new BigDecimal("10.00"), new BigDecimal("25.00")));
        }
        return compra;
    }

    /** Un artículo EN_TIENDA dentro de una compra nueva (sin guardar). */
    public static Articulo articuloEnTienda() {
        return compraCon(vendedor(), usuario(), 1).getArticulos().get(0);
    }
}
