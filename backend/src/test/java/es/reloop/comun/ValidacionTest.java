package es.reloop.comun;

import static org.assertj.core.api.Assertions.assertThat;

import es.reloop.compras.ArticuloRequest;
import es.reloop.compras.NuevaCompraRequest;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.VendedorRequest;
import es.reloop.inventario.Conservacion;
import es.reloop.inventario.RetiradaRequest;
import es.reloop.seguridad.LoginRequest;
import es.reloop.ventas.DevolucionRequest;
import es.reloop.ventas.LineaVentaRequest;
import es.reloop.ventas.MetodoPago;
import es.reloop.ventas.NuevaVentaRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Anotaciones de validación de los DTO de entrada: lo que el controlador rechazará con un 400. */
class ValidacionTest {

    private static Validator validator;

    @BeforeAll
    static void crearValidador() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    /** Rutas de los campos con error, p. ej. "vendedor.nombre" o "articulos[0].precioCompra". */
    private static Set<String> errores(Object dto) {
        return validator.validate(dto).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    private static VendedorRequest vendedor(String nombre) {
        return new VendedorRequest(nombre, "García López", TipoDocumento.DNI, "12345678Z", "C/ Mayor 1", null);
    }

    private static ArticuloRequest articulo(String categoria, String precioCompra) {
        return new ArticuloRequest("Consola", categoria, "Marca", null, null, null, Conservacion.BUENO,
                new BigDecimal(precioCompra), new BigDecimal("90.00"));
    }

    @Test
    void compraValida() {
        assertThat(errores(new NuevaCompraRequest(vendedor("Luis"), List.of(articulo("Electrónica", "50"))))).isEmpty();
    }

    @Test
    void compraSinArticulos() { // C1
        assertThat(errores(new NuevaCompraRequest(vendedor("Luis"), List.of()))).containsExactly("articulos");
    }

    @Test
    void validaElVendedorYCadaArticuloPorDentro() {
        var req = new NuevaCompraRequest(vendedor(" "), List.of(articulo("Electrónica", "-1")));
        assertThat(errores(req)).containsExactlyInAnyOrder("vendedor.nombre", "articulos[0].precioCompra");
    }

    @Test
    void textoMasLargoQueLaColumna() {
        var req = new NuevaCompraRequest(vendedor("Luis"), List.of(articulo("x".repeat(51), "50")));
        assertThat(errores(req)).containsExactly("articulos[0].categoria");
    }

    @Test
    void lineaDeVentaSinPrecioEsValidaPeroNoNegativa() { // V3
        assertThat(errores(new LineaVentaRequest(1L, null))).isEmpty();
        assertThat(errores(new LineaVentaRequest(1L, new BigDecimal("-5")))).containsExactly("precio");
        assertThat(errores(new LineaVentaRequest(null, BigDecimal.ONE))).containsExactly("articuloId");
    }

    @Test
    void ventaSinLineasNiMetodoDePago() {
        assertThat(errores(new NuevaVentaRequest(null, List.of()))).containsExactlyInAnyOrder("metodoPago", "lineas");
        assertThat(errores(new NuevaVentaRequest(MetodoPago.TARJETA, List.of(new LineaVentaRequest(1L, null))))).isEmpty();
    }

    @Test
    void motivosObligatorios() {
        assertThat(errores(new MotivoRequest(""))).containsExactly("motivo");
        assertThat(errores(new RetiradaRequest(null, null))).containsExactly("motivo");
        assertThat(errores(new DevolucionRequest(1L, " ", null))).containsExactlyInAnyOrder("motivo", "destino");
    }

    @Test
    void loginConEmailMalFormado() {
        assertThat(errores(new LoginRequest("no-es-un-email", "secreto"))).containsExactly("email");
        assertThat(errores(new LoginRequest("ana@reloop.es", ""))).containsExactly("password");
    }
}
