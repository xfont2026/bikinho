package br.com.bikinho.api.bicos;

import br.com.bikinho.api.catalogo.CategoriaRepository;
import br.com.bikinho.api.catalogo.ProfissaoRepository;
import br.com.bikinho.api.contas.TipoUsuario;
import br.com.bikinho.api.contas.Usuario;
import br.com.bikinho.api.contas.UsuarioRepository;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class BicoMapper {

    private final BicoService servico;
    private final CategoriaRepository categorias;
    private final ProfissaoRepository profissoes;
    private final UsuarioRepository usuarios;
    private final JdbcClient jdbc;

    BicoMapper(BicoService servico, CategoriaRepository categorias, ProfissaoRepository profissoes, UsuarioRepository usuarios,
               JdbcClient jdbc) {
        this.profissoes = profissoes;
        this.servico = servico;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.jdbc = jdbc;
    }

    BicoDto dto(Bico b, UUID usuario, TipoUsuario tipo, Double distanciaKm) {
        var c = categorias.findById(b.getCategoriaId()).orElseThrow();
        boolean contato = servico.revelaContato(b, usuario) || tipo == TipoUsuario.ADMIN;
        Integer nota = jdbc.sql("SELECT nota FROM avaliacao WHERE bico_id = ? AND avaliado_id = ?")
                .params(b.getId(), b.getPrestadorId()).query(Integer.class).optional().orElse(null);
        return new BicoDto(b.getId(), b.getTitulo(), b.getDescricao(),
                new BicoDto.CategoriaResumo(c.getId(), c.getNome(), c.getUnidade()),
                profissoes.findById(b.getProfissaoId() == null ? "" : b.getProfissaoId())
                        .map(p -> new BicoDto.ProfissaoResumo(p.getId(), p.getNome())).orElse(null),
                b.getQuantidade(), b.getAjustePct(),
                b.getValorCentavos(), b.getComissaoPrestadorPct(), b.getTaxaContratantePct(), b.split(),
                b.getStatus(), b.getData(), b.getBairro(), b.getCidade(),
                contato || b.doFornecedor(usuario) ? b.getEndereco() : null, distanciaKm,
                pessoa(b.getFornecedorId(), contato), pessoa(b.getPrestadorId(), contato), nota,
                servico.acoes(b, usuario, tipo), b.getCriadoEm(),
                b.getStatus() == StatusBico.ACEITO ? BicoService.prazoCancelamento(b) : null,
                b.getStatus() == StatusBico.CONCLUIDO ? servico.prazoContestacao(b) : null,
                b.doFornecedor(usuario) || b.doPrestador(usuario) || tipo == TipoUsuario.ADMIN ? contestacao(b.getId()) : null);
    }

    private BicoDto.Contestacao contestacao(UUID bico) {
        return jdbc.sql("""
                SELECT motivo, descricao, criada_em, resposta, respondida_em, decisao, observacao_suporte, decidida_em
                FROM contestacao WHERE bico_id = ?
                """).param(bico).query((rs, i) -> new BicoDto.Contestacao(rs.getString("motivo"), rs.getString("descricao"),
                        instante(rs, "criada_em"), rs.getString("resposta"), instante(rs, "respondida_em"),
                        rs.getString("decisao"), rs.getString("observacao_suporte"), instante(rs, "decidida_em")))
                .optional().orElse(null);
    }

    private static java.time.Instant instante(java.sql.ResultSet rs, String coluna) throws java.sql.SQLException {
        var t = rs.getTimestamp(coluna);
        return t == null ? null : t.toInstant();
    }

    private BicoDto.Pessoa pessoa(UUID id, boolean contato) {
        if (id == null) {
            return null;
        }
        Usuario u = usuarios.findById(id).orElseThrow();
        UUID foto = jdbc.sql("SELECT id FROM arquivo WHERE dono_id = ? AND tipo = 'FOTO'").param(id).query(UUID.class).optional().orElse(null);
        return new BicoDto.Pessoa(u.getId(), u.getNome(), contato ? u.getTelefone() : null, foto);
    }
}
