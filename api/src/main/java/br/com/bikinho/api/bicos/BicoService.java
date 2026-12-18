package br.com.bikinho.api.bicos;

import br.com.bikinho.api.catalogo.CatalogoService;
import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.comum.Cursor;
import br.com.bikinho.api.contas.TipoUsuario;
import br.com.bikinho.api.pagamentos.RecebimentoService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Todas as regras do ciclo de vida do bico. Cada transição trava a linha, grava em bico_evento e publica um evento. */
@Service
public class BicoService {

    private final BicoRepository bicos;
    private final CatalogoService catalogo;
    private final MatchService match;
    private final JdbcClient jdbc;
    private final ApplicationEventPublisher eventos;
    private final RecebimentoService recebimento;
    private final Duration prazoContestacao;

    /** Datas dos bicos são do fuso de São Paulo. */
    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** O fornecedor cancela um bico já pago, com estorno integral, até este tempo antes do início do dia marcado. */
    static final Duration ANTECEDENCIA_CANCELAMENTO = Duration.ofHours(24);

    public enum Motivo { NAO_COMPARECEU, SERVICO_INCOMPLETO, SERVICO_MAL_FEITO, OUTRO }

    public enum Decisao { LIBERAR, ESTORNAR }

    BicoService(BicoRepository bicos, CatalogoService catalogo, MatchService match, JdbcClient jdbc, ApplicationEventPublisher eventos,
                RecebimentoService recebimento, @Value("${bikinho.confirmacao-automatica}") Duration prazoContestacao) {
        this.recebimento = recebimento;
        this.prazoContestacao = prazoContestacao;
        this.bicos = bicos;
        this.catalogo = catalogo;
        this.match = match;
        this.jdbc = jdbc;
        this.eventos = eventos;
    }

    public record NovoBico(String categoriaId, String titulo, String descricao, BigDecimal quantidade, int ajustePct,
                           LocalDate data, double lat, double lng, String cep, String bairro, String cidade, String endereco,
                           String profissaoId) {

        public NovoBico(String categoriaId, String titulo, String descricao, BigDecimal quantidade, int ajustePct,
                        LocalDate data, double lat, double lng, String cep, String bairro, String cidade, String endereco) {
            this(categoriaId, titulo, descricao, quantidade, ajustePct, data, lat, lng, cep, bairro, cidade, endereco, null);
        }
    }

    @Transactional
    public Bico criar(UUID fornecedor, NovoBico n) {
        if (n.data().isBefore(LocalDate.now(FUSO))) {
            throw ApiException.invalido("data_no_passado", "A data desejada não pode estar no passado.");
        }
        String profissao = n.profissaoId() == null || n.profissaoId().isBlank() ? null : n.profissaoId();
        if (profissao != null && !catalogo.profissaoAtiva(profissao).getCategoriaId().equals(n.categoriaId())) {
            throw ApiException.invalido("profissao_fora_da_categoria", "A profissão escolhida não pertence a essa categoria.");
        }
        var est = catalogo.estimar(n.categoriaId(), n.quantidade(), n.ajustePct());
        Bico b = bicos.save(new Bico(fornecedor, n.categoriaId(), n.titulo().trim(), n.descricao(), n.quantidade(), n.ajustePct(),
                est.valorCentavos(), est.comissaoPrestadorPct(), est.taxaContratantePct(),
                n.lat(), n.lng(), n.cep(), n.bairro(), n.cidade(), n.endereco(), n.data(), profissao));
        registrar(b, null, StatusBico.ABERTO, fornecedor);
        return b;
    }

    /** Prestador reserva o bico; ele só vira ACEITO quando o pagamento do fornecedor for retido. */
    @Transactional
    public Bico aceitar(UUID prestador, UUID id) {
        Bico b = travar(id);
        exigir(b, StatusBico.ABERTO);
        if (b.doFornecedor(prestador)) {
            throw ApiException.proibido("Você não pode aceitar o próprio bico.");
        }
        if (!match.dentroDoRaio(prestador, id)) {
            throw ApiException.invalido("fora_do_raio", "Esse bico está fora do seu raio de atendimento.");
        }
        recebimento.exigirContaPara(prestador);
        b.reservarPara(prestador);
        return transicionar(b, StatusBico.AGUARDANDO_PAGAMENTO, prestador);
    }

    /**
     * Desfaz a reserva: antes do pagamento, o prestador desiste ou o fornecedor recusa; depois do pagamento (ACEITO),
     * só o prestador pode desistir, e o contratante é estornado. O bico volta a ficar aberto.
     */
    @Transactional
    public Bico liberar(UUID usuario, UUID id) {
        Bico b = travar(id);
        if (b.getStatus() == StatusBico.ACEITO) {
            if (!b.doPrestador(usuario)) {
                throw ApiException.proibido("Depois do pagamento só o prestador pode desistir; o contratante cancela o bico.");
            }
        } else {
            exigir(b, StatusBico.AGUARDANDO_PAGAMENTO);
            if (!b.doPrestador(usuario) && !b.doFornecedor(usuario)) {
                throw ApiException.proibido("Só o fornecedor ou o prestador reservado podem liberar o bico.");
            }
        }
        b.liberarPrestador();
        return transicionar(b, StatusBico.ABERTO, usuario);
    }

    @EventListener
    @Transactional
    public void aoReterPagamento(PagamentoRetido e) {
        Bico b = travar(e.bicoId());
        if (b.getStatus() == StatusBico.AGUARDANDO_PAGAMENTO) {
            transicionar(b, StatusBico.ACEITO, null);
        }
    }

    @Transactional
    public Bico concluir(UUID prestador, UUID id) {
        Bico b = travar(id);
        exigir(b, StatusBico.ACEITO);
        if (!b.doPrestador(prestador)) {
            throw ApiException.proibido("Só o prestador deste bico pode marcá-lo como concluído.");
        }
        return transicionar(b, StatusBico.CONCLUIDO, prestador);
    }

    @Transactional
    public Bico confirmar(UUID fornecedor, UUID id, int nota, String comentario) {
        Bico b = travar(id);
        exigir(b, StatusBico.CONCLUIDO);
        if (!b.doFornecedor(fornecedor)) {
            throw ApiException.proibido("Só o fornecedor deste bico pode confirmar o serviço.");
        }
        jdbc.sql("INSERT INTO avaliacao (id, bico_id, autor_id, avaliado_id, nota, comentario) VALUES (?, ?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), id, fornecedor, b.getPrestadorId(), nota, comentario).update();
        return transicionar(b, StatusBico.PAGO, fornecedor);
    }

    /** Prazo sem contestação venceu: libera o pagamento sem avaliação. */
    @Transactional
    public void confirmarAutomaticamente(UUID id) {
        Bico b = travar(id);
        if (b.getStatus() == StatusBico.CONCLUIDO) {
            transicionar(b, StatusBico.PAGO, null);
        }
    }

    @Transactional
    public Bico cancelar(UUID fornecedor, UUID id) {
        Bico b = travar(id);
        if (!b.doFornecedor(fornecedor)) {
            throw ApiException.proibido("Só o fornecedor deste bico pode cancelá-lo.");
        }
        switch (b.getStatus()) {
            case ABERTO, AGUARDANDO_PAGAMENTO -> { }
            case ACEITO -> {
                if (!Instant.now().isBefore(prazoCancelamento(b))) {
                    throw ApiException.conflito("cancelamento_fora_do_prazo",
                            "Depois do pagamento dá para cancelar até 24 h antes da data. Agora, se o prestador não vier, conteste o bico.");
                }
            }
            default -> throw ApiException.conflito("cancelamento_indisponivel",
                    "Esse bico não pode mais ser cancelado. Se algo deu errado com o serviço, conteste.");
        }
        return transicionar(b, StatusBico.CANCELADO, fornecedor);
    }

    /**
     * Fornecedor contesta: depois de "concluído", dentro do prazo de confirmação; ou com o bico pago e a data já passada
     * sem conclusão (prestador não apareceu). O bico para em EM_CONTESTACAO até o suporte decidir.
     */
    @Transactional
    public Bico contestar(UUID fornecedor, UUID id, Motivo motivo, String descricao) {
        Bico b = travar(id);
        if (!b.doFornecedor(fornecedor)) {
            throw ApiException.proibido("Só o fornecedor deste bico pode contestá-lo.");
        }
        if (!podeContestar(b)) {
            throw ApiException.conflito("contestacao_indisponivel", b.getStatus() == StatusBico.ACEITO
                    ? "Antes da data marcada não dá para contestar. Fale com o prestador ou cancele até 24 h antes."
                    : "Esse bico não pode mais ser contestado.");
        }
        jdbc.sql("INSERT INTO contestacao (id, bico_id, autor_id, motivo, descricao) VALUES (?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), id, fornecedor, motivo.name(), descricao.trim()).update();
        return transicionar(b, StatusBico.EM_CONTESTACAO, fornecedor);
    }

    /** O prestador conta o lado dele, uma vez, para o suporte decidir. */
    @Transactional
    public Bico responderContestacao(UUID prestador, UUID id, String resposta) {
        Bico b = travar(id);
        exigir(b, StatusBico.EM_CONTESTACAO);
        if (!b.doPrestador(prestador)) {
            throw ApiException.proibido("Só o prestador deste bico pode responder à contestação.");
        }
        int n = jdbc.sql("UPDATE contestacao SET resposta = ?, respondida_em = now() WHERE bico_id = ? AND resposta IS NULL")
                .params(resposta.trim(), id).update();
        if (n == 0) {
            throw ApiException.conflito("contestacao_ja_respondida", "Você já respondeu a essa contestação.");
        }
        return b;
    }

    /** Suporte decide a contestação: liberar paga o prestador (PAGO); estornar devolve tudo ao contratante (CANCELADO). */
    @Transactional
    public Bico decidirContestacao(UUID admin, UUID id, Decisao decisao, String observacao) {
        Bico b = travar(id);
        exigir(b, StatusBico.EM_CONTESTACAO);
        jdbc.sql("""
                UPDATE contestacao SET decisao = ?, observacao_suporte = ?, decidida_por = ?, decidida_em = now()
                WHERE bico_id = ?
                """).params(decisao == Decisao.LIBERAR ? "LIBERADO" : "ESTORNADO", observacao == null ? null : observacao.trim(), admin, id)
                .update();
        return transicionar(b, decisao == Decisao.LIBERAR ? StatusBico.PAGO : StatusBico.CANCELADO, admin);
    }

    /** Até quando o fornecedor cancela um bico pago com estorno integral: 24 h antes do início do dia marcado. */
    public static Instant prazoCancelamento(Bico b) {
        return b.getData().atStartOfDay(FUSO).toInstant().minus(ANTECEDENCIA_CANCELAMENTO);
    }

    /** Até quando o fornecedor confirma ou contesta um bico concluído; depois disso ele é confirmado sozinho. */
    public Instant prazoContestacao(Bico b) {
        return b.getConcluidoEm() == null ? null : b.getConcluidoEm().plus(prazoContestacao);
    }

    private boolean podeContestar(Bico b) {
        return switch (b.getStatus()) {
            case CONCLUIDO -> Instant.now().isBefore(prazoContestacao(b));
            case ACEITO -> LocalDate.now(FUSO).isAfter(b.getData());
            default -> false;
        };
    }

    /** Suporte (admin) cancela em qualquer etapa antes de PAGO; com pagamento retido, isso estorna o contratante. */
    @Transactional
    public Bico cancelarPeloSuporte(UUID admin, UUID id) {
        Bico b = travar(id);
        if (b.getStatus() == StatusBico.PAGO || b.getStatus() == StatusBico.CANCELADO) {
            throw ApiException.conflito("cancelamento_indisponivel", "Bico já pago ou cancelado.");
        }
        return transicionar(b, StatusBico.CANCELADO, admin);
    }

    @Transactional(readOnly = true)
    public Bico visivel(UUID usuario, TipoUsuario tipo, UUID id) {
        Bico b = bicos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Bico"));
        boolean parte = b.doFornecedor(usuario) || b.doPrestador(usuario);
        boolean abertoParaPrestador = tipo == TipoUsuario.PRESTADOR && b.getStatus() == StatusBico.ABERTO;
        if (!parte && !abertoParaPrestador && tipo != TipoUsuario.ADMIN) {
            throw ApiException.naoEncontrado("Bico");
        }
        return b;
    }

    @Transactional(readOnly = true)
    public List<Bico> meus(UUID usuario, TipoUsuario tipo, Cursor cursor, int limite) {
        String coluna = tipo == TipoUsuario.PRESTADOR ? "prestador_id" : "fornecedor_id";
        List<UUID> ids = jdbc.sql("""
                SELECT id FROM bico WHERE %s = :u
                  AND (CAST(:c AS timestamptz) IS NULL OR (criado_em, id) < (CAST(:c AS timestamptz), CAST(:cid AS uuid)))
                ORDER BY criado_em DESC, id DESC LIMIT :lim
                """.formatted(coluna))
                .param("u", usuario)
                .param("c", cursor == null ? null : java.sql.Timestamp.from(cursor.criadoEm()))
                .param("cid", cursor == null ? null : cursor.id())
                .param("lim", limite)
                .query(UUID.class).list();
        var porId = new java.util.HashMap<UUID, Bico>();
        bicos.findAllById(ids).forEach(b -> porId.put(b.getId(), b));
        return ids.stream().map(porId::get).toList();
    }

    /** Ações que o usuário pode fazer agora — o front só mostra os botões, a regra fica aqui. */
    public List<String> acoes(Bico b, UUID usuario, TipoUsuario tipo) {
        List<String> a = new ArrayList<>();
        boolean forn = b.doFornecedor(usuario);
        boolean prest = b.doPrestador(usuario);
        switch (b.getStatus()) {
            case ABERTO -> {
                if (tipo == TipoUsuario.PRESTADOR && !forn) a.add("aceitar");
                if (forn) a.add("cancelar");
            }
            case AGUARDANDO_PAGAMENTO -> {
                if (forn) a.addAll(List.of("pagar", "recusar_prestador", "cancelar"));
                if (prest) a.add("desistir");
            }
            case ACEITO -> {
                if (prest) a.addAll(List.of("concluir", "desistir"));
                if (forn && Instant.now().isBefore(prazoCancelamento(b))) a.add("cancelar");
                if (forn && podeContestar(b)) a.add("contestar");
            }
            case CONCLUIDO -> {
                if (forn) a.add("confirmar");
                if (forn && podeContestar(b)) a.add("contestar");
            }
            case EM_CONTESTACAO -> {
                if (prest && contestacaoSemResposta(b.getId())) a.add("responder_contestacao");
                if (tipo == TipoUsuario.ADMIN) a.add("decidir_contestacao");
            }
            default -> { }
        }
        return a;
    }

    /** Endereço completo e telefones só aparecem para as partes depois que o pagamento foi retido. */
    public boolean revelaContato(Bico b, UUID usuario) {
        return Set.of(StatusBico.ACEITO, StatusBico.CONCLUIDO, StatusBico.EM_CONTESTACAO, StatusBico.PAGO).contains(b.getStatus())
                && (b.doFornecedor(usuario) || b.doPrestador(usuario));
    }

    private boolean contestacaoSemResposta(UUID bico) {
        return jdbc.sql("SELECT resposta IS NULL FROM contestacao WHERE bico_id = ?").param(bico).query(Boolean.class)
                .optional().orElse(false);
    }

    private Bico travar(UUID id) {
        return bicos.travar(id).orElseThrow(() -> ApiException.naoEncontrado("Bico"));
    }

    private static void exigir(Bico b, StatusBico esperado) {
        if (b.getStatus() != esperado) {
            throw ApiException.conflito("status_invalido",
                    "Ação indisponível: o bico está " + b.getStatus().name().toLowerCase().replace('_', ' ') + ".");
        }
    }

    private Bico transicionar(Bico b, StatusBico para, UUID autor) {
        StatusBico de = b.getStatus();
        b.mudarStatus(para);
        registrar(b, de, para, autor);
        return b;
    }

    private void registrar(Bico b, StatusBico de, StatusBico para, UUID autor) {
        bicos.flush();
        jdbc.sql("INSERT INTO bico_evento (bico_id, de_status, para_status, autor_id) VALUES (?, ?, ?, ?)")
                .params(b.getId(), de == null ? null : de.name(), para.name(), autor).update();
        eventos.publishEvent(new BicoStatusAlterado(b.getId(), de, para, autor));
    }
}
