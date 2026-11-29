package br.com.bikinho.api.pagamentos;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PagamentoRepository extends JpaRepository<Pagamento, UUID> {
    Optional<Pagamento> findFirstByBicoIdAndStatusInOrderByCriadoEmDesc(UUID bicoId, Collection<Pagamento.Status> status);
    Optional<Pagamento> findFirstByBicoIdOrderByCriadoEmDesc(UUID bicoId);
    Optional<Pagamento> findByProvedorAndIdExterno(String provedor, String idExterno);
}
