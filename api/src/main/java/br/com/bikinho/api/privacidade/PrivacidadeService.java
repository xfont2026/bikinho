package br.com.bikinho.api.privacidade;

import br.com.bikinho.api.arquivos.ArquivoService;

import br.com.bikinho.api.bicos.BicoService;
import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.contas.TipoUsuario;
import br.com.bikinho.api.contas.Usuario;
import br.com.bikinho.api.contas.UsuarioRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Direitos do titular (LGPD art. 18): ver os próprios dados e excluir a conta. */
@Service
public class PrivacidadeService {

    private static final Logger log = LoggerFactory.getLogger(PrivacidadeService.class);
    static final List<String> EM_ANDAMENTO = List.of("AGUARDANDO_PAGAMENTO", "ACEITO", "CONCLUIDO", "EM_CONTESTACAO");

    private final UsuarioRepository usuarios;
    private final BicoService bicos;
    private final JdbcClient jdbc;
    private final ArquivoService arquivos;

    PrivacidadeService(UsuarioRepository usuarios, BicoService bicos, JdbcClient jdbc, ArquivoService arquivos) {
        this.arquivos = arquivos;
        this.usuarios = usuarios;
        this.bicos = bicos;
        this.jdbc = jdbc;
    }

    /** Tudo que o Bikinho guarda sobre a pessoa, num JSON só. Tokens e segredos ficam de fora (só se diz que existem). */
    @Transactional(readOnly = true)
    public Map<String, Object> exportar(UUID id) {
        Usuario u = usuarios.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Usuário"));
        var dados = new LinkedHashMap<String, Object>();
        dados.put("geradoEm", Instant.now());
        var conta = new LinkedHashMap<String, Object>();
        conta.put("id", u.getId());
        conta.put("tipo", u.getTipo());
        conta.put("nome", u.getNome());
        conta.put("telefone", u.getTelefone());
        conta.put("email", u.getEmail());
        conta.put("criadoEm", u.getCriadoEm());
        conta.put("termosAceitosEm", u.getConsentimentoEm());
        conta.put("termosVersao", u.getTermosVersao());
        dados.put("conta", conta);
        dados.put("areaDeAtendimento", lista("SELECT bairro, cidade, lat, lng, raio_km FROM prestador_area WHERE usuario_id = :u", id));
        dados.put("perfilProfissional", lista("SELECT apresentacao, anos_experiencia, disponivel, atualizado_em FROM prestador_perfil WHERE usuario_id = :u", id));
        dados.put("profissoes", lista("SELECT profissao_id FROM prestador_profissao WHERE usuario_id = :u", id));
        dados.put("arquivos", lista("SELECT id, tipo, conteudo_tipo, tamanho, titulo, criado_em FROM arquivo WHERE dono_id = :u ORDER BY tipo, ordem", id));
        dados.put("habilidades", lista("SELECT categoria_id FROM prestador_habilidade WHERE usuario_id = :u", id));
        dados.put("bicos", lista("""
                SELECT id, CASE WHEN fornecedor_id = :u THEN 'contratante' ELSE 'prestador' END AS papel, titulo, descricao,
                       categoria_id, status, valor_centavos, data, bairro, cidade, endereco, criado_em
                FROM bico WHERE fornecedor_id = :u OR prestador_id = :u ORDER BY criado_em DESC
                """, id));
        dados.put("pagamentos", lista("""
                SELECT p.id, p.bico_id, p.provedor, p.status, p.valor_total_centavos, p.criado_em FROM pagamento p
                JOIN bico b ON b.id = p.bico_id WHERE b.fornecedor_id = :u OR p.recebedor_id = :u ORDER BY p.criado_em DESC
                """, id));
        dados.put("avaliacoesFeitas", lista("SELECT bico_id, nota, comentario, criado_em FROM avaliacao WHERE autor_id = :u", id));
        dados.put("avaliacoesRecebidas", lista("SELECT bico_id, nota, comentario, criado_em FROM avaliacao WHERE avaliado_id = :u", id));
        dados.put("contaDeRecebimento", lista("SELECT provedor, conta_externa, conectado_em FROM conta_recebimento WHERE usuario_id = :u", id));
        dados.put("aparelhosComAvisos", lista("SELECT plataforma, criado_em FROM dispositivo_push WHERE usuario_id = :u", id));
        dados.put("preferenciasDeAviso", lista("SELECT bicos_novos, silencio_inicio, silencio_fim FROM preferencia_aviso WHERE usuario_id = :u", id));
        return dados;
    }

    /**
     * Exclui a conta: cancela os bicos abertos, apaga o que não precisa ser guardado e anonimiza o resto. Bicos e
     * pagamentos já feitos ficam (sem endereço) porque a lei obriga guardar registros financeiros; nenhum deles volta a
     * apontar para a pessoa.
     */
    @Transactional
    public void excluir(UUID id) {
        Usuario u = usuarios.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Usuário"));
        if (u.getTipo() == TipoUsuario.ADMIN) {
            throw ApiException.conflito("admin_nao_exclui", "Conta de administrador sai pela configuração da plataforma, não pelo app.");
        }
        int andamento = jdbc.sql("""
                SELECT count(*) FROM bico WHERE (fornecedor_id = :u OR prestador_id = :u) AND status IN (:s)
                """).param("u", id).param("s", EM_ANDAMENTO).query(Integer.class).single();
        if (andamento > 0) {
            throw ApiException.conflito("conta_com_bicos_em_andamento",
                    "Você tem " + andamento + (andamento == 1 ? " bico em andamento" : " bicos em andamento")
                            + ". Conclua ou cancele antes de excluir a conta.");
        }
        jdbc.sql("SELECT id FROM bico WHERE fornecedor_id = :u AND status = 'ABERTO'").param("u", id).query(UUID.class).list()
                .forEach(b -> bicos.cancelar(id, b));

        arquivos.apagarTudo(id);
        String telefone = u.getTelefone();
        for (String sql : List.of(
                "DELETE FROM refresh_token WHERE usuario_id = :u",
                "DELETE FROM dispositivo_push WHERE usuario_id = :u",
                "DELETE FROM aviso_pendente WHERE usuario_id = :u",
                "DELETE FROM preferencia_aviso WHERE usuario_id = :u",
                "DELETE FROM prestador_habilidade WHERE usuario_id = :u",
                "DELETE FROM prestador_profissao WHERE usuario_id = :u",
                "DELETE FROM prestador_perfil WHERE usuario_id = :u",
                "DELETE FROM prestador_area WHERE usuario_id = :u",
                "DELETE FROM oauth_estado WHERE usuario_id = :u",
                "DELETE FROM conta_recebimento WHERE usuario_id = :u",
                "UPDATE bico SET endereco = 'Endereço removido', cep = NULL WHERE fornecedor_id = :u")) {
            jdbc.sql(sql).param("u", id).update();
        }
        jdbc.sql("DELETE FROM otp_codigo WHERE telefone = :t").param("t", telefone).update();
        u.anonimizar();
        log.info("Conta {} excluída a pedido do titular.", id);
    }

    private List<Map<String, Object>> lista(String sql, UUID usuario) {
        return jdbc.sql(sql).param("u", usuario).query().listOfRows();
    }
}
