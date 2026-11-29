package br.com.bikinho.api.catalogo;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxaRepository extends JpaRepository<Taxa, Long> {
    Optional<Taxa> findFirstByVigenteDesdeLessThanEqualOrderByVigenteDesdeDescIdDesc(Instant agora);
}
