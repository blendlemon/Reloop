package es.reloop.inventario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

// JpaSpecificationExecutor aporta findAll(Specification, Pageable) para el listado con filtros
public interface ArticuloRepository extends JpaRepository<Articulo, Long>,
        JpaSpecificationExecutor<Articulo> {
}
