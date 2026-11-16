package es.reloop.compras;

import org.springframework.data.jpa.repository.JpaRepository;

// GET /api/compras?pagina=0 usa findAll(Pageable), heredado de JpaRepository
public interface CompraRepository extends JpaRepository<Compra, Long> {
}
