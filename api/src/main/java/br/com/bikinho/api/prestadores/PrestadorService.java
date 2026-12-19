package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.arquivos.ArquivoService;
import br.com.bikinho.api.arquivos.ArquivoService.ArquivoInfo;
import br.com.bikinho.api.arquivos.TipoArquivo;

import br.com.bikinho.api.catalogo.CatalogoService;
import br.com.bikinho.api.comum.ApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrestadorService {

    private final PrestadorAreaRepository areas;
    private final CatalogoService catalogo;
    private final ArquivoService arquivos;
    private final JdbcClient jdbc;

    PrestadorService(PrestadorAreaRepository areas, CatalogoService catalogo, ArquivoService arquivos, JdbcClient jdbc) {
        this.areas = areas;
        this.catalogo = catalogo;
        this.arquivos = arquivos;
        this.jdbc = jdbc;
    }

    // --- Perfil profissional ---------------------------------------------------------------------------------------

    /** O que o próprio prestador vê e edita. Sem linha em prestador_perfil: tudo vazio e disponível. */
    public record PerfilProfissional(String apresentacao, Integer anosExperiencia, boolean disponivel, ArquivoInfo foto,
                                     List<ArquivoInfo> portfolio, List<ArquivoInfo> certificados) {}

    @Transactional(readOnly = true)
    public PerfilProfissional profissional(UUID prestador) {
        record Linha(String apresentacao, Integer anos, boolean disponivel) {}
        var l = jdbc.sql("SELECT apresentacao, anos_experiencia, disponivel FROM prestador_perfil WHERE usuario_id = ?")
                .param(prestador).query((rs, i) -> new Linha(rs.getString(1), (Integer) rs.getObject(2), rs.getBoolean(3)))
                .optional().orElse(new Linha(null, null, true));
        return new PerfilProfissional(l.apresentacao(), l.anos(), l.disponivel(),
                arquivos.listar(prestador, TipoArquivo.FOTO).stream().findFirst().orElse(null),
                arquivos.listar(prestador, TipoArquivo.PORTFOLIO), arquivos.listar(prestador, TipoArquivo.CERTIFICADO));
    }

    @Transactional
    public PerfilProfissional definirApresentacao(UUID prestador, String apresentacao, Integer anosExperiencia) {
        String texto = apresentacao == null || apresentacao.isBlank() ? null : apresentacao.strip();
        jdbc.sql("""
                INSERT INTO prestador_perfil (usuario_id, apresentacao, anos_experiencia) VALUES (:u, :a, :n)
                ON CONFLICT (usuario_id) DO UPDATE SET apresentacao = :a, anos_experiencia = :n, atualizado_em = now()
                """).param("u", prestador).param("a", texto).param("n", anosExperiencia).update();
        return profissional(prestador);
    }

    @Transactional
    public PerfilProfissional definirDisponivel(UUID prestador, boolean disponivel) {
        jdbc.sql("""
                INSERT INTO prestador_perfil (usuario_id, disponivel) VALUES (:u, :d)
                ON CONFLICT (usuario_id) DO UPDATE SET disponivel = :d, atualizado_em = now()
                """).param("u", prestador).param("d", disponivel).update();
        return profissional(prestador);
    }

    /** O que um contratante (ou qualquer pessoa logada) vê. Só nome curto e cidade: nada de telefone, bairro ou documento. */
    public record PerfilPublico(UUID id, String nome, UUID foto, String apresentacao, Integer anosExperiencia,
                                boolean disponivel, List<String> profissoes, String cidade, Reputacao reputacao,
                                int bicosConcluidos, java.time.Instant membroDesde, List<ArquivoInfo> portfolio,
                                List<CertificadoPublico> certificados, List<AvaliacaoPublica> avaliacoes) {}

    /** "conferido" fica falso até existir verificação de documentos pelo suporte: o selo não é prometido antes. */
    public record CertificadoPublico(String titulo, java.time.Instant enviadoEm, boolean conferido) {}

    public record AvaliacaoPublica(int nota, String comentario, java.time.Instant quando) {}

    @Transactional(readOnly = true)
    public Optional<PerfilPublico> perfilPublico(UUID prestador) {
        record Pessoa(String nome, java.time.Instant desde) {}
        var pessoa = jdbc.sql("SELECT nome, criado_em FROM usuario WHERE id = ? AND tipo = 'PRESTADOR' AND status = 'ATIVO'")
                .param(prestador).query((rs, i) -> new Pessoa(rs.getString(1), rs.getTimestamp(2).toInstant())).optional();
        if (pessoa.isEmpty()) return Optional.empty();
        var p = profissional(prestador);
        List<String> nomesProfissoes = jdbc.sql("""
                SELECT pr.nome FROM prestador_profissao pp JOIN profissao pr ON pr.id = pp.profissao_id
                WHERE pp.usuario_id = ? ORDER BY pr.ordem, pr.nome
                """).param(prestador).query(String.class).list();
        int concluidos = jdbc.sql("SELECT count(*) FROM bico WHERE prestador_id = ? AND status = 'PAGO'")
                .param(prestador).query(Integer.class).single();
        var avaliacoes = jdbc.sql("""
                SELECT nota, comentario, criado_em FROM avaliacao WHERE avaliado_id = ? ORDER BY criado_em DESC LIMIT 5
                """).param(prestador).query((rs, i) -> new AvaliacaoPublica(rs.getInt(1), rs.getString(2), rs.getTimestamp(3).toInstant())).list();
        return Optional.of(new PerfilPublico(prestador, nomeCurto(pessoa.get().nome()), p.foto() == null ? null : p.foto().id(),
                p.apresentacao(), p.anosExperiencia(), p.disponivel(), nomesProfissoes,
                area(prestador).map(PrestadorArea::getCidade).orElse(null), reputacao(prestador), concluidos,
                pessoa.get().desde(), p.portfolio(),
                p.certificados().stream().map(c -> new CertificadoPublico(c.titulo(), c.criadoEm(), false)).toList(),
                avaliacoes));
    }

    /** "Maria da Silva Souza" vira "Maria S.". */
    static String nomeCurto(String nome) {
        if (nome == null || nome.isBlank()) return "Prestador";
        String[] partes = nome.strip().split("\\s+");
        if (partes.length == 1) return partes[0];
        return partes[0] + " " + Character.toUpperCase(partes[partes.length - 1].charAt(0)) + ".";
    }

    @Transactional
    public PrestadorArea definirArea(UUID prestador, double lat, double lng, BigDecimal raioKm, String cep, String bairro, String cidade) {
        PrestadorArea a = areas.findById(prestador).orElseGet(() -> new PrestadorArea(prestador));
        a.atualizar(lat, lng, raioKm, cep, bairro, cidade);
        return areas.save(a);
    }

    @Transactional
    public List<String> definirHabilidades(UUID prestador, Set<String> categorias) {
        categorias.forEach(catalogo::categoriaAtiva);
        jdbc.sql("DELETE FROM prestador_habilidade WHERE usuario_id = ?").param(prestador).update();
        for (String c : categorias) {
            jdbc.sql("INSERT INTO prestador_habilidade (usuario_id, categoria_id) VALUES (?, ?)").param(prestador).param(c).update();
        }
        return habilidades(prestador);
    }

    /** Máximo de profissões por prestador: o bastante para quem faz de tudo, sem virar lista de tudo. */
    public static final int MAX_PROFISSOES = 15;

    /**
     * Troca as profissões do prestador. As habilidades (categorias) passam a ser exatamente as categorias dessas
     * profissões, porque é por elas que o raio, o filtro "só minhas habilidades" e o aviso de bico novo funcionam.
     * Lista vazia não apaga as habilidades: quem ainda usa só categorias (versões antigas do app) não perde nada.
     */
    @Transactional
    public List<String> definirProfissoes(UUID prestador, Set<String> ids) {
        if (ids.size() > MAX_PROFISSOES) {
            throw ApiException.invalido("profissoes_demais", "Escolha até " + MAX_PROFISSOES + " profissões.");
        }
        var escolhidas = ids.stream().map(catalogo::profissaoAtiva).toList();
        jdbc.sql("DELETE FROM prestador_profissao WHERE usuario_id = ?").param(prestador).update();
        for (var p : escolhidas) {
            jdbc.sql("INSERT INTO prestador_profissao (usuario_id, profissao_id) VALUES (?, ?)").param(prestador).param(p.getId()).update();
        }
        if (!escolhidas.isEmpty()) {
            definirHabilidades(prestador, new java.util.TreeSet<>(escolhidas.stream().map(p -> p.getCategoriaId()).toList()));
        }
        return profissoes(prestador);
    }

    @Transactional(readOnly = true)
    public List<String> profissoes(UUID prestador) {
        return jdbc.sql("SELECT profissao_id FROM prestador_profissao WHERE usuario_id = ? ORDER BY profissao_id")
                .param(prestador).query(String.class).list();
    }

    @Transactional(readOnly = true)
    public Optional<PrestadorArea> area(UUID prestador) {
        return areas.findById(prestador);
    }

    @Transactional(readOnly = true)
    public List<String> habilidades(UUID prestador) {
        return jdbc.sql("SELECT categoria_id FROM prestador_habilidade WHERE usuario_id = ? ORDER BY categoria_id")
                .param(prestador).query(String.class).list();
    }

    public record Reputacao(Double media, int avaliacoes) {}

    @Transactional(readOnly = true)
    public Reputacao reputacao(UUID usuario) {
        return jdbc.sql("SELECT round(avg(nota)::numeric, 1)::float8 AS media, count(*)::int AS n FROM avaliacao WHERE avaliado_id = ?")
                .param(usuario)
                .query((rs, i) -> new Reputacao(rs.getObject("media") == null ? null : rs.getDouble("media"), rs.getInt("n")))
                .single();
    }
}
