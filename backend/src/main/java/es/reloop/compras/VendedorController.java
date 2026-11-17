package es.reloop.compras;

import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vendedores")
public class VendedorController {

    private final CompraService servicio;

    public VendedorController(CompraService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/vendedores?documento=12345678Z → 200 con el vendedor, o 404 si no existe. */
    @GetMapping
    public VendedorDto buscar(@RequestParam @NotBlank String documento) {
        return servicio.buscarVendedor(documento);
    }
}
