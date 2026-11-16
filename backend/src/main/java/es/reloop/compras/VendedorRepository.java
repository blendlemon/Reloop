package es.reloop.compras;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface VendedorRepository extends JpaRepository<Vendedor, Long> {

    // Regla C2: si el vendedor ya existe por su documento, se reutiliza
    Optional<Vendedor> findByNumeroDocumento(String numeroDocumento);
}
