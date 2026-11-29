package br.com.bikinho.api.contas;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface OtpCodigoRepository extends JpaRepository<OtpCodigo, Long> {
    Optional<OtpCodigo> findFirstByTelefoneOrderByCriadoEmDesc(String telefone);
}
