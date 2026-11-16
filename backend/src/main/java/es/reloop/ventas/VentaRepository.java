package es.reloop.ventas;

import org.springframework.data.jpa.repository.JpaRepository;

// GET /api/ventas?pagina=0 usa findAll(Pageable), heredado de JpaRepository
public interface VentaRepository extends JpaRepository<Venta, Long> {
}
