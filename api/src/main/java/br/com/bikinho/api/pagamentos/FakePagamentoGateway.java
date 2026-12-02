package br.com.bikinho.api.pagamentos;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Desenvolvimento e homologação: aprova na hora e não movimenta dinheiro. Nunca ativar em produção. */
@Component
@ConditionalOnProperty(name = "bikinho.pagamento.provedor", havingValue = "fake")
class FakePagamentoGateway implements PagamentoGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePagamentoGateway.class);

    @Override
    public String provedor() { return "fake"; }

    @Override
    public Cobranca cobrar(Pagamento p, DadosCobranca dados) {
        log.warn("[FAKE] Cobrança aprovada sem movimentar dinheiro: bico {} total {} centavos", p.getBicoId(), p.getValorTotalCentavos());
        return new Cobranca("fake_" + UUID.randomUUID(), Pagamento.Status.RETIDO, null, null, null, null);
    }

    @Override
    public void liberar(Pagamento p) {
        log.warn("[FAKE] Split liberado: repasse {} / comissão {} centavos", p.getRepasseCentavos(), p.getComissaoCentavos());
    }

    @Override
    public void cancelar(Pagamento p) {
        log.warn("[FAKE] Cobrança {} cancelada", p.getIdExterno());
    }

    @Override
    public Optional<EventoWebhook> interpretar(Map<String, String> cabecalhos, Map<String, String> parametros, String corpo) {
        return Optional.empty();
    }
}
