package es.reloop.inventario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;

// JpaSpecificationExecutor aporta findAll(Specification, Pageable) para el listado con filtros
public interface ArticuloRepository extends JpaRepository<Articulo, Long>,
        JpaSpecificationExecutor<Articulo> {

    // Corrección de un vendedor: sus datos figuran en la entrada del libro de cada uno de sus artículos
    List<Articulo> findByCompraVendedorId(Long vendedorId);
}
