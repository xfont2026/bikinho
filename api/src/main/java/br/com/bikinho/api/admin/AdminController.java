package br.com.bikinho.api.admin;

import br.com.bikinho.api.catalogo.Categoria;
import br.com.bikinho.api.catalogo.CategoriaRepository;
import br.com.bikinho.api.catalogo.Profissao;
import br.com.bikinho.api.catalogo.ProfissaoRepository;
import br.com.bikinho.api.catalogo.CatalogoService;
import br.com.bikinho.api.catalogo.Taxa;
import br.com.bikinho.api.catalogo.TaxaRepository;
import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.contas.Usuario;
import br.com.bikinho.api.bicos.BicoService;
import br.com.bikinho.api.contas.UsuarioAtual;
import br.com.bikinho.api.contas.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Protegido por hasRole('ADMIN') no SecurityConfig (/api/v1/admin/**). */
@RestController
@RequestMapping("/admin")
class AdminController {

    private final CatalogoService catalogo;
    private final CategoriaRepository categorias;
    private final ProfissaoRepository profissoes;
    private final TaxaRepository taxas;
    private final UsuarioRepository usuarios;
    private final JdbcClient jdbc;
    private final BicoService bicos;

    AdminController(CatalogoService catalogo, CategoriaRepository categorias, ProfissaoRepository profissoes, TaxaRepository taxas,
                    UsuarioRepository usuarios, JdbcClient jdbc, BicoService bicos) {
        this.profissoes = profissoes;
        this.bicos = bicos;
        this.catalogo = catalogo;
        this.categorias = categorias;
        this.taxas = taxas;
        this.usuarios = usuarios;
        this.jdbc = jdbc;
    }

    record TaxaDto(BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct, Instant vigenteDesde) {
        static TaxaDto de(Taxa t) {
            return new TaxaDto(t.getComissaoPrestadorPct(), t.getTaxaContratantePct(), t.getVigenteDesde());
        }
    }

    record PedidoTaxa(@NotNull @DecimalMin("0") @DecimalMax("40") BigDecimal comissaoPrestadorPct,
                      @NotNull @DecimalMin("0") @DecimalMax("20") BigDecimal taxaContratantePct) {}

    record CategoriaAdminDto(String id, String nome, String unidade, long precoUnidadeCentavos, long minimoCentavos,
                             String exemplos, boolean ativa, String grupo, int ordem) {
        static CategoriaAdminDto de(Categoria c) {
            return new CategoriaAdminDto(c.getId(), c.getNome(), c.getUnidade(), c.getPrecoUnidadeCentavos(), c.getMinimoCentavos(),
                    c.getExemplos(), c.isAtiva(), c.getGrupo(), c.getOrdem());
        }
    }

    /** prestadores: quantos marcaram a profissão (ajuda a decidir antes de desativar). */
    record ProfissaoAdminDto(String id, String nome, String categoriaId, int ordem, boolean ativa, long prestadores) {}

    record PedidoProfissao(@Pattern(regexp = "[a-z0-9-]{2,60}") String id, @NotBlank @Size(max = 60) String nome,
                           @NotBlank String categoriaId, @Min(0) @Max(9999) Integer ordem, Boolean ativa) {}

    record PedidoCategoria(@Pattern(regexp = "[a-z0-9-]{2,40}") String id, @NotBlank @Size(max = 60) String nome,
                           @Size(max = 20) String unidade, @Min(0) long precoUnidadeCentavos,
                           @Min(0) long minimoCentavos, @Size(max = 160) String exemplos, Boolean ativa,
                           @Size(max = 60) String grupo, @Min(0) @Max(9999) Integer ordem) {
        /** Toda categoria é cobrada por hora, a menos que o admin diga outra unidade. */
        String unidadeOuHora() {
            return unidade == null || unidade.isBlank() ? "hora" : unidade.trim();
        }
    }

    record UsuarioAdminDto(UUID id, String tipo, String nome, String telefone, String bairro, BigDecimal raioKm,
                           String status, int bicos, Instant criadoEm) {}

    record PedidoStatus(@NotNull Usuario.Status status) {}

    record Painel(long comissaoRealizadaCentavos, long comissaoAReceberCentavos, long volumeTransacionadoCentavos,
                  long bicosPublicados, long prestadores, long fornecedores,
                  Map<String, Long> bicosPorStatus, List<PorCategoria> bicosPorCategoria) {}

    record PorCategoria(String categoriaId, String nome, long bicos) {}

    // ----- painel -----

    /** Comissão e volume usam as taxas gravadas em cada bico. "A receber" = bicos com pagamento retido ainda não liberado. */
    @GetMapping("/painel")
    Painel painel() {
        String split = """
                SELECT
                  coalesce(sum(CASE WHEN status = 'PAGO' THEN plataforma END), 0) AS realizada,
                  coalesce(sum(CASE WHEN status IN ('ACEITO','CONCLUIDO','EM_CONTESTACAO') THEN plataforma END), 0) AS a_receber,
                  coalesce(sum(CASE WHEN status = 'PAGO' THEN paga END), 0) AS volume,
                  count(*) AS publicados
                FROM (
                  SELECT status,
                         valor_centavos + round(valor_centavos * taxa_contratante_pct / 100) AS paga,
                         round(valor_centavos * taxa_contratante_pct / 100) + round(valor_centavos * comissao_prestador_pct / 100) AS plataforma
                  FROM bico) s
                """;
        var totais = jdbc.sql(split).query((rs, i) -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4)}).single();
        Map<String, Long> porStatus = new java.util.LinkedHashMap<>();
        for (var s : br.com.bikinho.api.bicos.StatusBico.values()) {
            porStatus.put(s.name(), 0L);
        }
        jdbc.sql("SELECT status, count(*) FROM bico GROUP BY status")
                .query((rs, i) -> Map.entry(rs.getString(1), rs.getLong(2))).list().forEach(e -> porStatus.put(e.getKey(), e.getValue()));
        var porCat = jdbc.sql("""
                SELECT c.id, c.nome, count(b.id) FROM categoria c JOIN bico b ON b.categoria_id = c.id
                GROUP BY c.id, c.nome ORDER BY count(b.id) DESC, c.nome
                """).query((rs, i) -> new PorCategoria(rs.getString(1), rs.getString(2), rs.getLong(3))).list();
        var perfis = jdbc.sql("SELECT count(*) FILTER (WHERE tipo = 'PRESTADOR'), count(*) FILTER (WHERE tipo = 'FORNECEDOR') FROM usuario WHERE status = 'ATIVO'")
                .query((rs, i) -> new long[]{rs.getLong(1), rs.getLong(2)}).single();
        return new Painel(totais[0], totais[1], totais[2], totais[3], perfis[0], perfis[1], porStatus, porCat);
    }

    // ----- taxas -----

    @GetMapping("/taxas")
    TaxaDto taxa() {
        return TaxaDto.de(catalogo.taxaVigente());
    }

    /** Cria uma nova taxa vigente. Bicos já publicados mantêm as taxas que foram gravadas neles. */
    @PutMapping("/taxas")
    @Transactional
    TaxaDto definirTaxa(Authentication auth, @Valid @RequestBody PedidoTaxa p) {
        return TaxaDto.de(taxas.save(new Taxa(p.comissaoPrestadorPct(), p.taxaContratantePct(), UsuarioAtual.id(auth))));
    }

    // ----- categorias -----

    @GetMapping("/categorias")
    List<CategoriaAdminDto> categorias() {
        return categorias.findAllByOrderByOrdemAscNomeAsc().stream().map(CategoriaAdminDto::de).toList();
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    CategoriaAdminDto criarCategoria(@Valid @RequestBody PedidoCategoria p) {
        if (p.id() == null) {
            throw ApiException.invalido("id_obrigatorio", "Informe o identificador da categoria (ex.: pintura).");
        }
        if (categorias.existsById(p.id())) {
            throw ApiException.conflito("categoria_existe", "Já existe uma categoria com esse identificador.");
        }
        Categoria nova = new Categoria(p.id(), p.nome(), p.unidadeOuHora(), p.precoUnidadeCentavos(), p.minimoCentavos(), p.exemplos());
        nova.organizar(p.grupo(), p.ordem());
        return CategoriaAdminDto.de(categorias.save(nova));
    }

    @PutMapping("/categorias/{id}")
    @Transactional
    CategoriaAdminDto atualizarCategoria(@PathVariable String id, @Valid @RequestBody PedidoCategoria p) {
        Categoria c = categorias.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Categoria"));
        c.atualizar(p.nome(), p.unidadeOuHora(), p.precoUnidadeCentavos(), p.minimoCentavos(), p.exemplos(), p.ativa() == null || p.ativa());
        c.organizar(p.grupo(), p.ordem());
        return CategoriaAdminDto.de(c);
    }

    // ----- profissões -----

    @GetMapping("/profissoes")
    List<ProfissaoAdminDto> profissoes() {
        var contagem = new java.util.HashMap<String, Long>();
        jdbc.sql("SELECT profissao_id, count(*) AS n FROM prestador_profissao GROUP BY profissao_id")
                .query((rs, i) -> contagem.put(rs.getString("profissao_id"), rs.getLong("n"))).list();
        return profissoes.findAllByOrderByOrdemAscNomeAsc().stream()
                .map(p -> new ProfissaoAdminDto(p.getId(), p.getNome(), p.getCategoriaId(), p.getOrdem(), p.isAtiva(),
                        contagem.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @PostMapping("/profissoes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    ProfissaoAdminDto criarProfissao(@Valid @RequestBody PedidoProfissao p) {
        if (p.id() == null) {
            throw ApiException.invalido("id_obrigatorio", "Informe o identificador da profissão (ex.: eletricista).");
        }
        if (profissoes.existsById(p.id())) {
            throw ApiException.conflito("profissao_existe", "Já existe uma profissão com esse identificador.");
        }
        exigirCategoria(p.categoriaId());
        Profissao nova = profissoes.save(new Profissao(p.id(), p.nome(), p.categoriaId(), p.ordem() == null ? 100 : p.ordem()));
        return new ProfissaoAdminDto(nova.getId(), nova.getNome(), nova.getCategoriaId(), nova.getOrdem(), nova.isAtiva(), 0);
    }

    /**
     * Mudar a categoria de uma profissão não mexe nas habilidades de quem já a marcou: elas são recalculadas quando o
     * prestador salvar as profissões de novo. Desativar esconde a profissão das escolhas, sem apagar de quem já tem.
     */
    @PutMapping("/profissoes/{id}")
    @Transactional
    ProfissaoAdminDto atualizarProfissao(@PathVariable String id, @Valid @RequestBody PedidoProfissao p) {
        Profissao atual = profissoes.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Profissão"));
        exigirCategoria(p.categoriaId());
        atual.atualizar(p.nome(), p.categoriaId(), p.ordem() == null ? atual.getOrdem() : p.ordem(), p.ativa() == null || p.ativa());
        long n = jdbc.sql("SELECT count(*) FROM prestador_profissao WHERE profissao_id = ?").param(id).query(Long.class).single();
        return new ProfissaoAdminDto(atual.getId(), atual.getNome(), atual.getCategoriaId(), atual.getOrdem(), atual.isAtiva(), n);
    }

    private void exigirCategoria(String id) {
        if (!categorias.existsById(id)) {
            throw ApiException.invalido("categoria_invalida", "Categoria inexistente.");
        }
    }

    // ----- usuários -----

    @GetMapping("/usuarios")
    List<UsuarioAdminDto> usuarios() {
        return jdbc.sql("""
                SELECT u.id, u.tipo, u.nome, u.telefone, a.bairro, a.raio_km, u.status, u.criado_em,
                       (SELECT count(*) FROM bico b WHERE b.fornecedor_id = u.id OR b.prestador_id = u.id)::int AS bicos
                FROM usuario u LEFT JOIN prestador_area a ON a.usuario_id = u.id
                WHERE u.tipo IS DISTINCT FROM 'ADMIN'
                ORDER BY u.criado_em DESC
                """).query((rs, i) -> new UsuarioAdminDto(rs.getObject("id", UUID.class), rs.getString("tipo"), rs.getString("nome"),
                rs.getString("telefone"), rs.getString("bairro"), rs.getBigDecimal("raio_km"), rs.getString("status"),
                rs.getInt("bicos"), rs.getTimestamp("criado_em").toInstant())).list();
    }

    @PutMapping("/usuarios/{id}/status")
    @Transactional
    void status(@PathVariable UUID id, @Valid @RequestBody PedidoStatus p) {
        usuarios.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Usuário")).setStatus(p.status());
    }

    // ----- bicos (suporte) -----

    /** Último pagamento do bico: RETIDO quer dizer que cancelar agora devolve o dinheiro ao contratante. */
    record BicoAdminDto(UUID id, String titulo, String status, String contratante, String contratanteTelefone,
                        String prestador, String prestadorTelefone, long pagaCentavos, String pagamento, Instant criadoEm,
                        ContestacaoAdmin contestacao) {}

    /** Contestação aberta ou decidida: o que o contratante alegou e o que o prestador respondeu. */
    record ContestacaoAdmin(String motivo, String descricao, Instant criadaEm, String resposta, String decisao) {}

    record PedidoDecisao(@NotNull BicoService.Decisao decisao, @Size(max = 500) String observacao) {}

    /** "andamento" = ainda dá para cancelar (antes de PAGO), contestações primeiro; "todos" = os 200 mais recentes. */
    @GetMapping("/bicos")
    List<BicoAdminDto> bicos(@RequestParam(defaultValue = "andamento") String filtro) {
        boolean todos = "todos".equals(filtro);
        return jdbc.sql("""
                SELECT b.id, b.titulo, b.status, f.nome AS contratante, f.telefone AS contratante_tel, p.nome AS prestador,
                       p.telefone AS prestador_tel,
                       b.valor_centavos + round(b.valor_centavos * b.taxa_contratante_pct / 100) AS paga,
                       (SELECT pg.status FROM pagamento pg WHERE pg.bico_id = b.id ORDER BY pg.criado_em DESC LIMIT 1) AS pagamento,
                       b.criado_em, c.motivo, c.descricao, c.criada_em, c.resposta, c.decisao
                FROM bico b JOIN usuario f ON f.id = b.fornecedor_id LEFT JOIN usuario p ON p.id = b.prestador_id
                LEFT JOIN contestacao c ON c.bico_id = b.id
                WHERE :todos OR b.status IN ('ABERTO', 'AGUARDANDO_PAGAMENTO', 'ACEITO', 'CONCLUIDO', 'EM_CONTESTACAO')
                ORDER BY b.status = 'EM_CONTESTACAO' DESC, b.criado_em DESC LIMIT 200
                """).param("todos", todos)
                .query((rs, i) -> new BicoAdminDto(rs.getObject("id", UUID.class), rs.getString("titulo"), rs.getString("status"),
                        rs.getString("contratante"), rs.getString("contratante_tel"), rs.getString("prestador"),
                        rs.getString("prestador_tel"), rs.getLong("paga"), rs.getString("pagamento"),
                        rs.getTimestamp("criado_em").toInstant(),
                        rs.getString("motivo") == null ? null : new ContestacaoAdmin(rs.getString("motivo"), rs.getString("descricao"),
                                rs.getTimestamp("criada_em").toInstant(), rs.getString("resposta"), rs.getString("decisao"))))
                .list();
    }

    /** Suporte decide uma contestação: LIBERAR paga o prestador; ESTORNAR devolve tudo ao contratante. */
    @PostMapping("/bicos/{id}/contestacao/decisao")
    void decidirContestacao(@PathVariable UUID id, Authentication auth, @Valid @RequestBody PedidoDecisao p) {
        bicos.decidirContestacao(UsuarioAtual.id(auth), id, p.decisao(), p.observacao());
    }

    /** Suporte: cancela o bico; se o pagamento já foi retido, o contratante é estornado no provedor. */
    @PostMapping("/bicos/{id}/cancelar")
    void cancelarBico(@PathVariable UUID id, Authentication auth) {
        bicos.cancelarPeloSuporte(UsuarioAtual.id(auth), id);
    }
}
