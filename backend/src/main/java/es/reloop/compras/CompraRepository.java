package es.reloop.compras;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

// GET /api/compras?pagina=0 usa findAll(Pageable), heredado de JpaRepository
public interface CompraRepository extends JpaRepository<Compra, Long> {

    // Ficha del vendedor: sus compras, la más reciente primero
    List<Compra> findByVendedorIdOrderByFechaHoraDesc(Long vendedorId);

    // Lista de vendedores: cuántas compras tiene cada uno
    long countByVendedorId(Long vendedorId);
}
