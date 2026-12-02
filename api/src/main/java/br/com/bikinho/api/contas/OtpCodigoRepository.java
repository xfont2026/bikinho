package br.com.bikinho.api.contas;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface OtpCodigoRepository extends JpaRepository<OtpCodigo, Long> {
    Optional<OtpCodigo> findFirstByTelefoneOrderByCriadoEmDesc(String telefone);

    long countByTelefoneAndCriadoEmAfter(String telefone, Instant desde);

    long countByIpAndCriadoEmAfter(String ip, Instant desde);

    long countByCriadoEmAfter(Instant desde);

    @Modifying
    @Query("DELETE FROM OtpCodigo o WHERE o.criadoEm < :antes")
    int apagarAntesDe(@Param("antes") Instant antes);
}
