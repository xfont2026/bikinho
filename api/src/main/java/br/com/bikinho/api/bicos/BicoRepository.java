package br.com.bikinho.api.bicos;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BicoRepository extends JpaRepository<Bico, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bico b where b.id = :id")
    Optional<Bico> travar(UUID id);

    @Query("select b.id from Bico b where b.status = br.com.bikinho.api.bicos.StatusBico.CONCLUIDO and b.concluidoEm < :limite")
    List<UUID> concluidosAntesDe(Instant limite);
}
