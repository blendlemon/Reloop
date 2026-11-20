package es.reloop.compras;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

// JpaSpecificationExecutor: lista de vendedores con búsqueda por nombre, apellidos o documento
public interface VendedorRepository extends JpaRepository<Vendedor, Long>, JpaSpecificationExecutor<Vendedor> {

    // Regla C2: si el vendedor ya existe por su documento, se reutiliza
    Optional<Vendedor> findByNumeroDocumento(String numeroDocumento);
}
