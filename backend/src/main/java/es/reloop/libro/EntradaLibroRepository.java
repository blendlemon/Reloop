package es.reloop.libro;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EntradaLibroRepository extends JpaRepository<EntradaLibro, Long> {

    // Consulta y exportación CSV del libro por fechas (ambos extremos incluidos)
    List<EntradaLibro> findByFechaHoraBetweenOrderByNumeroAsc(LocalDateTime desde, LocalDateTime hasta);

    // Regla C5: al anular una compra se marcan como anuladas las entradas de sus artículos
    Optional<EntradaLibro> findByArticuloId(Long articuloId);
}
