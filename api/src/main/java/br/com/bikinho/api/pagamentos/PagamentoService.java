package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.bicos.Bico;
import br.com.bikinho.api.bicos.BicoRepository;
import br.com.bikinho.api.bicos.BicoStatusAlterado;
import br.com.bikinho.api.bicos.PagamentoRetido;
import br.com.bikinho.api.bicos.StatusBico;
import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.contas.UsuarioRepository;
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
    private final Gateways gateways;
    private final ApplicationEventPublisher eventos;
    private final UsuarioRepository usuarios;

    PagamentoService(PagamentoRepository pagamentos, BicoRepository bicos, Gateways gateways,
                     ApplicationEventPublisher eventos, UsuarioRepository usuarios) {
        this.pagamentos = pagamentos;
        this.bicos = bicos;
        this.gateways = gateways;
        this.eventos = eventos;
        this.usuarios = usuarios;
    }

    @Transactional
    public Pagamento iniciar(UUID fornecedor, UUID bicoId) {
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
        Pagamento p = pagamentos.save(new Pagamento(bicoId, b.getPrestadorId(), gateways.atual().provedor(), s.contratantePagaCentavos(),
                s.plataformaCentavos(), s.prestadorRecebeCentavos()));
        String email = usuarios.findById(fornecedor).map(u -> u.getEmail()).orElse(null);
        var cobranca = gateways.atual().cobrar(p, new PagamentoGateway.DadosCobranca("Bikinho: " + b.getTitulo(), email));
        p.registrar(cobranca);
        aplicar(p, cobranca.status());
        return p;
    }

    @Transactional
    public void webhook(String provedor, Map<String, String> cabecalhos, Map<String, String> parametros, String corpo) {
        // Webhook só do provedor ativo: o fake carregado para pagamentos antigos não pode ser acionado de fora.
        PagamentoGateway gateway = gateways.atual();
        if (!gateway.provedor().equals(provedor)) {
            throw ApiException.naoEncontrado("Provedor");
        }
        gateway.interpretar(cabecalhos, parametros, corpo).ifPresent(ev ->
                pagamentos.findByProvedorAndIdExterno(provedor, ev.idExterno()).ifPresent(p -> {
                    if (ev.status() == Pagamento.Status.RETIDO && p.getStatus() != Pagamento.Status.RETIDO && !aindaEsperaEste(p)) {
                        // Pix pago depois de vencer, de o bico ser cancelado ou de outro pagamento valer: devolve
                        p.mudar(Pagamento.Status.RETIDO);
                        gateways.de(p).cancelar(p);
                        p.mudar(Pagamento.Status.ESTORNADO);
                        return;
                    }
                    aplicar(p, ev.status());
                }));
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
                gateways.de(p).liberar(p);
                p.mudar(Pagamento.Status.LIBERADO);
            });
        }
        // Voltar a ABERTO (fornecedor recusou / prestador desistiu) ou cancelar em qualquer etapa (inclusive pelo suporte)
        if (e.para() == StatusBico.CANCELADO || (e.de() == StatusBico.AGUARDANDO_PAGAMENTO && e.para() == StatusBico.ABERTO)) {
            pagamentos.findFirstByBicoIdAndStatusInOrderByCriadoEmDesc(e.bicoId(), ATIVOS).ifPresent(p -> {
                gateways.de(p).cancelar(p);
                p.mudar(p.getStatus() == Pagamento.Status.RETIDO ? Pagamento.Status.ESTORNADO : Pagamento.Status.FALHOU);
            });
        }
    }

    /** O bico ainda aguarda pagamento, com o mesmo prestador, e este é o pagamento ativo dele. */
    private boolean aindaEsperaEste(Pagamento p) {
        return bicos.findById(p.getBicoId())
                .filter(b -> b.getStatus() == StatusBico.AGUARDANDO_PAGAMENTO && b.doPrestador(p.getRecebedorId()))
                .filter(b -> p.getStatus() == Pagamento.Status.PENDENTE)
                .isPresent();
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
