package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.bicos.Bico;
import br.com.bikinho.api.bicos.BicoRepository;
import br.com.bikinho.api.bicos.BicoStatusAlterado;
import br.com.bikinho.api.bicos.PagamentoRetido;
import br.com.bikinho.api.bicos.StatusBico;
import br.com.bikinho.api.comum.ApiException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O dinheiro nunca passa pela conta do Bikinho: só o gateway cobra, retém e divide. A API confia apenas no gateway. */
@Service
public class PagamentoService {

    private static final List<Pagamento.Status> ATIVOS = List.of(Pagamento.Status.PENDENTE, Pagamento.Status.RETIDO);

    private final PagamentoRepository pagamentos;
    private final BicoRepository bicos;
    private final PagamentoGateway gateway;
    private final ApplicationEventPublisher eventos;

    PagamentoService(PagamentoRepository pagamentos, BicoRepository bicos, PagamentoGateway gateway, ApplicationEventPublisher eventos) {
        this.pagamentos = pagamentos;
        this.bicos = bicos;
        this.gateway = gateway;
        this.eventos = eventos;
    }

    public record Checkout(Pagamento pagamento, String checkoutUrl, String pixCopiaECola) {}

    @Transactional
    public Checkout iniciar(UUID fornecedor, UUID bicoId) {
        Bico b = bicos.travar(bicoId).orElseThrow(() -> ApiException.naoEncontrado("Bico"));
        if (!b.doFornecedor(fornecedor)) {
            throw ApiException.proibido("Só o fornecedor deste bico pode pagar.");
        }
        if (b.getStatus() != StatusBico.AGUARDANDO_PAGAMENTO) {
            throw ApiException.conflito("status_invalido", "O pagamento só é feito depois que um prestador aceita o bico.");
        }
        if (pagamentos.findFirstByBicoIdAndStatusInOrderByCriadoEmDesc(bicoId, ATIVOS).isPresent()) {
            throw ApiException.conflito("pagamento_em_andamento", "Já existe um pagamento em andamento para este bico.");
        }
        var s = b.split();
        Pagamento p = pagamentos.save(new Pagamento(bicoId, gateway.provedor(), s.contratantePagaCentavos(),
                s.plataformaCentavos(), s.prestadorRecebeCentavos()));
        var cobranca = gateway.cobrar(p, "Bikinho: " + b.getTitulo());
        p.registrarExterno(cobranca.idExterno());
        aplicar(p, cobranca.status());
        return new Checkout(p, cobranca.checkoutUrl(), cobranca.pixCopiaECola());
    }

    @Transactional
    public void webhook(String provedor, Map<String, String> cabecalhos, String corpo) {
        if (!gateway.provedor().equals(provedor)) {
            throw ApiException.naoEncontrado("Provedor");
        }
        gateway.interpretar(cabecalhos, corpo).ifPresent(ev ->
                pagamentos.findByProvedorAndIdExterno(provedor, ev.idExterno()).ifPresent(p -> aplicar(p, ev.status())));
    }

    @Transactional(readOnly = true)
    public Pagamento ultimo(UUID usuario, UUID bicoId) {
        Bico b = bicos.findById(bicoId).orElseThrow(() -> ApiException.naoEncontrado("Bico"));
        if (!b.doFornecedor(usuario) && !b.doPrestador(usuario)) {
            throw ApiException.naoEncontrado("Bico");
        }
        return pagamentos.findFirstByBicoIdOrderByCriadoEmDesc(bicoId).orElseThrow(() -> ApiException.naoEncontrado("Pagamento"));
    }

    /** Pagamento acompanha o bico: PAGO libera o split; voltar para ABERTO ou cancelar estorna o que estiver ativo. */
    @EventListener
    public void aoMudarBico(BicoStatusAlterado e) {
        if (e.para() == StatusBico.PAGO) {
            pagamentos.findFirstByBicoIdAndStatusInOrderByCriadoEmDesc(e.bicoId(), List.of(Pagamento.Status.RETIDO)).ifPresent(p -> {
                gateway.liberar(p);
                p.mudar(Pagamento.Status.LIBERADO);
            });
        }
        if (e.de() == StatusBico.AGUARDANDO_PAGAMENTO && (e.para() == StatusBico.ABERTO || e.para() == StatusBico.CANCELADO)) {
            pagamentos.findFirstByBicoIdAndStatusInOrderByCriadoEmDesc(e.bicoId(), ATIVOS).ifPresent(p -> {
                gateway.cancelar(p);
                p.mudar(p.getStatus() == Pagamento.Status.RETIDO ? Pagamento.Status.ESTORNADO : Pagamento.Status.FALHOU);
            });
        }
    }

    private void aplicar(Pagamento p, Pagamento.Status novo) {
        if (p.getStatus() == novo) {
            return;
        }
        p.mudar(novo);
        if (novo == Pagamento.Status.RETIDO) {
            eventos.publishEvent(new PagamentoRetido(p.getBicoId()));
        }
    }
}
