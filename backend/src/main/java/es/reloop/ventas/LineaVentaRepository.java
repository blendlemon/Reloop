package es.reloop.ventas;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface LineaVentaRepository extends JpaRepository<LineaVenta, Long> {

    // POST /api/ventas/{id}/devoluciones: la línea tiene que pertenecer a esa venta
    Optional<LineaVenta> findByIdAndVentaId(Long id, Long ventaId);
}
