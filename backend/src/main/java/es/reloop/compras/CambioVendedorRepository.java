package es.reloop.compras;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CambioVendedorRepository extends JpaRepository<CambioVendedor, Long> {

    // Historial de la ficha del vendedor, del más reciente al más antiguo
    List<CambioVendedor> findByVendedorIdOrderByFechaHoraDesc(Long vendedorId);
}
