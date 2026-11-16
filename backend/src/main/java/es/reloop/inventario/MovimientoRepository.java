package es.reloop.inventario;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    // Historial de la ficha del artículo, del más antiguo al más reciente
    List<Movimiento> findByArticuloIdOrderByFechaHoraAsc(Long articuloId);
}
