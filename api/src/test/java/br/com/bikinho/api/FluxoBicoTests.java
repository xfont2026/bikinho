package br.com.bikinho.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Ciclo completo do MVP contra um PostGIS real: cadastro, match por raio, aceite, pagamento, conclusão, confirmação. */
@SpringBootTest(properties = {"bikinho.otp.sender=teste", "bikinho.push.sender=teste", "bikinho.push.silencio-padrao=", "bikinho.limites.auth-por-minuto=0", "bikinho.limites.geral-por-minuto=0", "bikinho.admin-telefones=11900000000"})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, OtpCapturado.class, PushCapturado.class})
class FluxoBicoTests {

    // Coordenadas aproximadas do centro dos bairros (São Paulo)
    static final double[] VILA_MARIANA = {-23.589, -46.634};
    static final double[] SAUDE = {-23.618, -46.639};     // ~3,3 km da Vila Mariana
    static final double[] PINHEIROS = {-23.567, -46.693};  // ~6,5 km da Vila Mariana

    @Autowired MockMvc mvc;
    @Autowired OtpCapturado otp;
    @Autowired PushCapturado push;
    @Autowired org.springframework.jdbc.core.simple.JdbcClient jdbc;
    @Autowired br.com.bikinho.api.notificacoes.AvisoBicosNovos avisos;

    @org.junit.jupiter.api.BeforeEach
    void limparBanco() {
        jdbc.sql("""
                TRUNCATE dispositivo_push, avaliacao, pagamento, bico_evento, bico, prestador_habilidade, prestador_area,
                         refresh_token, otp_codigo, taxa, usuario CASCADE
                """).update();
        jdbc.sql("INSERT INTO taxa (comissao_prestador_pct, taxa_contratante_pct) VALUES (12, 5)").update();
        push.enviados.clear();
    }

    @Test
    void cicloCompletoDoBico() throws Exception {
        String forn = cadastrar("11988881020", "FORNECEDOR", "Mercadinho Boa Vista");
        String joao = cadastrar("11966665566", "PRESTADOR", "João Pereira");
        String bia = cadastrar("11955557788", "PRESTADOR", "Bia Lima");
        String admin = entrar("11900000000").accessToken;

        definirArea(joao, SAUDE, 8);
        definirArea(bia, PINHEIROS, 4);
        mvc.perform(com(joao, put("/api/v1/prestadores/me/habilidades")).content("{\"categorias\":[\"mudanca\",\"jardim\"]}"))
                .andExpect(status().isOk());

        // catálogo e estimativa são públicos; tudo por hora: R$ 50/h × 3 h = R$ 150
        mvc.perform(get("/api/v1/categorias")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(17))
                .andExpect(jsonPath("$[16].id").value("outros"))       // "Outros serviços" sempre por último
                .andExpect(jsonPath("$[*].unidade").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("hora"))));
        mvc.perform(json(post("/api/v1/estimativas")).content("{\"categoriaId\":\"mudanca\",\"quantidade\":3,\"ajustePct\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorCentavos").value(15000))
                .andExpect(jsonPath("$.split.contratantePagaCentavos").value(15750))
                .andExpect(jsonPath("$.split.prestadorRecebeCentavos").value(13200))
                .andExpect(jsonPath("$.split.plataformaCentavos").value(2550));
        mvc.perform(json(post("/api/v1/estimativas")).content("{\"categoriaId\":\"mudanca\",\"quantidade\":3,\"ajustePct\":40}"))
                .andExpect(status().is4xxClientError());

        // prestador não publica bico
        mvc.perform(com(joao, post("/api/v1/bicos")).content(novoBico())).andExpect(status().isForbidden());

        String bicoJson = mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.valorCentavos").value(15000))
                .andExpect(jsonPath("$.acoes[0]").value("cancelar"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(bicoJson, "$.id");

        // match: só o João alcança a Vila Mariana
        mvc.perform(com(forn, get("/api/v1/bicos/" + id + "/prestadores-no-raio")))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.prestadores[0].nome").value("João Pereira"))
                .andExpect(jsonPath("$.prestadores[0].temHabilidade").value(true));
        mvc.perform(com(bia, get("/api/v1/bicos/proximos")))
                .andExpect(jsonPath("$.itens.length()").value(0))
                .andExpect(jsonPath("$.foraDoRaio").value(1));
        mvc.perform(com(bia, post("/api/v1/bicos/" + id + "/aceitar")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("fora_do_raio"));
        mvc.perform(com(joao, get("/api/v1/bicos/proximos").param("somenteHabilidades", "true")))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].endereco").doesNotExist())
                .andExpect(jsonPath("$.itens[0].fornecedor.telefone").doesNotExist())
                .andExpect(jsonPath("$.itens[0].acoes[0]").value("aceitar"));

        // admin muda a taxa: o bico já publicado mantém 12% + 5%
        mvc.perform(com(admin, put("/api/v1/admin/taxas")).content("{\"comissaoPrestadorPct\":20,\"taxaContratantePct\":10}"))
                .andExpect(status().isOk());
        mvc.perform(com(forn, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.comissaoPrestadorPct").value(12.0))
                .andExpect(jsonPath("$.split.plataformaCentavos").value(2550));
        mvc.perform(com(forn, get("/api/v1/admin/painel"))).andExpect(status().isForbidden());

        // aceite reserva, mas só vira ACEITO depois do pagamento
        mvc.perform(com(joao, post("/api/v1/bicos/" + id + "/aceitar")))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"))
                .andExpect(jsonPath("$.endereco").doesNotExist());
        mvc.perform(com(joao, post("/api/v1/bicos/" + id + "/concluir")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("status_invalido"));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.hasItems("pagar", "recusar_prestador", "cancelar")));

        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RETIDO"))
                .andExpect(jsonPath("$.valorTotalCentavos").value(15750))
                .andExpect(jsonPath("$.repasseCentavos").value(13200));
        mvc.perform(com(joao, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.status").value("ACEITO"))
                .andExpect(jsonPath("$.endereco").value("Rua Domingos de Morais, 100"))
                .andExpect(jsonPath("$.fornecedor.telefone").value("5511988881020"))
                .andExpect(jsonPath("$.acoes[0]").value("concluir"));
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/cancelar")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("cancelamento_indisponivel"));

        mvc.perform(com(joao, post("/api/v1/bicos/" + id + "/concluir"))).andExpect(jsonPath("$.status").value("CONCLUIDO"));
        mvc.perform(com(joao, post("/api/v1/bicos/" + id + "/confirmar")).content("{\"nota\":5}")).andExpect(status().isForbidden());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/confirmar")).content("{\"nota\":5,\"comentario\":\"Rápido e caprichoso\"}"))
                .andExpect(jsonPath("$.status").value("PAGO"))
                .andExpect(jsonPath("$.nota").value(5));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(jsonPath("$.status").value("LIBERADO"));

        mvc.perform(com(joao, get("/api/v1/prestadores/me")))
                .andExpect(jsonPath("$.reputacao.media").value(5.0))
                .andExpect(jsonPath("$.reputacao.avaliacoes").value(1));
        mvc.perform(com(joao, get("/api/v1/bicos/meus"))).andExpect(jsonPath("$.itens.length()").value(1));
        // com o gateway "fake" o prestador não precisa conectar conta para receber
        mvc.perform(com(joao, get("/api/v1/prestadores/me/recebimento")))
                .andExpect(jsonPath("$.exigido").value(false)).andExpect(jsonPath("$.provedor").value("fake"));
        mvc.perform(com(joao, post("/api/v1/prestadores/me/recebimento/conectar"))).andExpect(status().isConflict());
        mvc.perform(com(admin, get("/api/v1/admin/painel")))
                .andExpect(jsonPath("$.comissaoRealizadaCentavos").value(2550))
                .andExpect(jsonPath("$.volumeTransacionadoCentavos").value(15750))
                .andExpect(jsonPath("$.bicosPorStatus.PAGO").value(1));
    }

    @Test
    void desistirDevolveOBicoParaAbertoECancelarEncerra() throws Exception {
        String forn = cadastrar("11977770001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977770002", "PRESTADOR", "Rafa Santos");
        definirArea(rafa, VILA_MARIANA, 5);
        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/desistir")))
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.prestador").doesNotExist());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(jsonPath("$.status").value("CANCELADO"));
        mvc.perform(com(rafa, get("/api/v1/bicos/" + id))).andExpect(status().isOk());
    }

    @Test
    void depoisDePagoSoOSuporteCancelaEEstornaOContratante() throws Exception {
        String forn = cadastrar("11977770011", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977770012", "PRESTADOR", "Rafa Santos");
        String admin = entrar("11900000000").accessToken;
        definirArea(rafa, VILA_MARIANA, 5);
        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().isCreated());

        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(status().isConflict());
        mvc.perform(com(forn, post("/api/v1/admin/bicos/" + id + "/cancelar"))).andExpect(status().isForbidden());
        mvc.perform(com(admin, get("/api/v1/admin/bicos")))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("ACEITO"))
                .andExpect(jsonPath("$[0].pagamento").value("RETIDO"))
                .andExpect(jsonPath("$[0].pagaCentavos").value(15750));
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + id + "/cancelar"))).andExpect(status().is2xxSuccessful());
        mvc.perform(com(admin, get("/api/v1/admin/bicos"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(com(admin, get("/api/v1/admin/bicos").param("filtro", "todos"))).andExpect(jsonPath("$[0].pagamento").value("ESTORNADO"));

        mvc.perform(com(forn, get("/api/v1/bicos/" + id))).andExpect(jsonPath("$.status").value("CANCELADO"));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(jsonPath("$.status").value("ESTORNADO"));
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + id + "/cancelar"))).andExpect(status().isConflict());
    }

    @Test
    void pushParaOPrestadorNoRaioEAoLongoDoBico() throws Exception {
        String forn = cadastrar("11977780001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977780002", "PRESTADOR", "Rafa Santos");   // no raio, sem habilidades marcadas
        String duda = cadastrar("11977780003", "PRESTADOR", "Duda Alves");    // no raio, mas só faz jardim
        String bia = cadastrar("11977780004", "PRESTADOR", "Bia Lima");       // fora do raio
        definirArea(rafa, SAUDE, 8);
        definirArea(duda, VILA_MARIANA, 5);
        definirArea(bia, PINHEIROS, 4);
        mvc.perform(com(duda, put("/api/v1/prestadores/me/habilidades")).content("{\"categorias\":[\"jardim\"]}"))
                .andExpect(status().isOk());

        String tRafa = "ExponentPushToken[rafaAAAAAAAAAAAA]";
        registrarAparelho(rafa, tRafa);
        registrarAparelho(duda, "ExponentPushToken[dudaAAAAAAAAAAAA]");
        registrarAparelho(bia, "ExponentPushToken[biaAAAAAAAAAAAAA]");
        registrarAparelho(rafa, "ExponentPushToken[MortoAAAAAAAAAAA]");
        mvc.perform(com(rafa, post("/api/v1/me/dispositivos")).content("{\"token\":\"qualquer coisa\",\"plataforma\":\"android\"}"))
                .andExpect(status().isBadRequest());

        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");

        esperar(() -> push.para(tRafa).size() == 1);
        var novo = push.para(tRafa).getFirst().push();
        assertThat(novo.titulo()).isEqualTo("Bico novo a 3,3 km");
        assertThat(novo.corpo()).isEqualTo("Tirar entulho do terreno dos fundos · R$ 132,00 para você");
        assertThat(novo.dados()).containsEntry("tela", "perto").containsEntry("bicoId", id);
        assertThat(push.enviados).extracting(e -> e.token()).doesNotContain(
                "ExponentPushToken[dudaAAAAAAAAAAAA]", "ExponentPushToken[biaAAAAAAAAAAAAA]");
        // o Expo disse que o token "Morto" não existe mais: ele sai do banco
        esperar(() -> jdbc.sql("SELECT count(*) FROM dispositivo_push WHERE token LIKE '%Morto%'").query(Integer.class).single() == 0);

        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/recusar-prestador"))).andExpect(jsonPath("$.status").value("ABERTO"));
        esperar(() -> push.para(tRafa).size() == 2);
        assertThat(push.para(tRafa).get(1).push().titulo()).isEqualTo("O contratante seguiu sem você");

        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().isCreated());
        esperar(() -> push.para(tRafa).size() == 3);
        assertThat(push.para(tRafa).get(2).push().titulo()).isEqualTo("Pagamento garantido, pode ir");

        // ao sair, o app remove o token: nada mais chega nesse aparelho
        mvc.perform(com(rafa, post("/api/v1/me/dispositivos/remover")).content("{\"token\":\"" + tRafa + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/concluir"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/confirmar")).content("{\"nota\":5}")).andExpect(status().isOk());
        Thread.sleep(300);
        assertThat(push.para(tRafa)).hasSize(3);
    }

    @Test
    void bicosNovosRespeitamIntervaloViramResumoEPodemSerDesligados() throws Exception {
        String forn = cadastrar("11977790001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977790002", "PRESTADOR", "Rafa Santos");
        definirArea(rafa, SAUDE, 8);
        String t = "ExponentPushToken[rafaBBBBBBBBBBBB]";
        registrarAparelho(rafa, t);

        mvc.perform(com(rafa, get("/api/v1/me/avisos")))
                .andExpect(jsonPath("$.bicosNovos").value(true)).andExpect(jsonPath("$.silencioInicio").doesNotExist());

        // dois bicos seguidos: só o primeiro avisa na hora, o segundo espera o intervalo
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico())).andExpect(status().isCreated());
        esperar(() -> push.para(t).size() == 1);
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico())).andExpect(status().isCreated());
        esperar(() -> jdbc.sql("SELECT count(*) FROM aviso_pendente").query(Integer.class).single() == 1);
        avisos.enviarResumos();
        assertThat(push.para(t)).hasSize(1);

        // passado o intervalo, o retido chega como resumo
        jdbc.sql("UPDATE preferencia_aviso SET ultimo_aviso_em = now() - interval '20 minutes'").update();
        avisos.enviarResumos();
        assertThat(push.para(t)).hasSize(2);
        assertThat(push.para(t).get(1).push().titulo()).isEqualTo("Bico novo a 3,3 km");
        assertThat(jdbc.sql("SELECT count(*) FROM aviso_pendente").query(Integer.class).single()).isZero();

        // desligado: nem avisa nem guarda
        mvc.perform(com(rafa, put("/api/v1/me/avisos")).content("{\"bicosNovos\":false,\"silencioInicio\":22,\"silencioFim\":7}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.silencioInicio").value(22));
        jdbc.sql("UPDATE preferencia_aviso SET ultimo_aviso_em = NULL").update();
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico())).andExpect(status().isCreated());
        Thread.sleep(300);
        assertThat(push.para(t)).hasSize(2);
        assertThat(jdbc.sql("SELECT count(*) FROM aviso_pendente").query(Integer.class).single()).isZero();

        mvc.perform(com(rafa, put("/api/v1/me/avisos")).content("{\"bicosNovos\":true,\"silencioInicio\":22}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void ninguemVeNemMexeEmBicoOuPagamentoDosOutros() throws Exception {
        String dona = cadastrar("11977800001", "FORNECEDOR", "Dona do bico");
        String outra = cadastrar("11977800002", "FORNECEDOR", "Outra contratante");
        String joao = cadastrar("11977800003", "PRESTADOR", "João Pereira");
        String intruso = cadastrar("11977800004", "PRESTADOR", "Prestador intruso");
        definirArea(joao, SAUDE, 8);
        definirArea(intruso, SAUDE, 8);
        String id = JsonPath.read(mvc.perform(com(dona, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(joao, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());

        // outra contratante: não vê, não paga, não cancela, não recusa, não confirma
        mvc.perform(com(outra, get("/api/v1/bicos/" + id))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, get("/api/v1/bicos/" + id + "/prestadores-no-raio"))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, post("/api/v1/bicos/" + id + "/recusar-prestador"))).andExpect(status().is4xxClientError());
        mvc.perform(com(outra, get("/api/v1/bicos/meus"))).andExpect(jsonPath("$.itens.length()").value(0));

        // prestador que não reservou: não vê endereço nem contato, não desiste nem conclui pelo outro
        mvc.perform(com(intruso, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.endereco").doesNotExist()).andExpect(jsonPath("$.fornecedor.telefone").doesNotExist());
        mvc.perform(com(intruso, post("/api/v1/bicos/" + id + "/desistir"))).andExpect(status().is4xxClientError());
        mvc.perform(com(intruso, post("/api/v1/bicos/" + id + "/concluir"))).andExpect(status().is4xxClientError());
        mvc.perform(com(intruso, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().is4xxClientError());

        // ninguém fora do admin entra no admin, nem cancela pelo suporte
        for (String quem : new String[] {dona, joao}) {
            mvc.perform(com(quem, get("/api/v1/admin/bicos"))).andExpect(status().isForbidden());
            mvc.perform(com(quem, post("/api/v1/admin/bicos/" + id + "/cancelar"))).andExpect(status().isForbidden());
            mvc.perform(com(quem, get("/api/v1/admin/usuarios"))).andExpect(status().isForbidden());
        }
        // sem token, nada
        mvc.perform(get("/api/v1/bicos/" + id)).andExpect(status().isUnauthorized());

        mvc.perform(com(dona, get("/api/v1/bicos/" + id))).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
    }

    @Test
    void exportarDadosEExcluirAConta() throws Exception {
        String forn = cadastrar("11977810001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977810002", "PRESTADOR", "Rafa Santos");
        String admin = entrar("11900000000").accessToken;
        definirArea(rafa, SAUDE, 8);
        registrarAparelho(rafa, "ExponentPushToken[rafaCCCCCCCCCCCC]");
        String emAndamento = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        String aberto = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(rafa, post("/api/v1/bicos/" + emAndamento + "/aceitar"))).andExpect(status().isOk());

        mvc.perform(com(forn, get("/api/v1/me/dados")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conta.telefone").value("5511977810001"))
                .andExpect(jsonPath("$.conta.termosVersao").isNotEmpty())
                .andExpect(jsonPath("$.bicos.length()").value(2));
        mvc.perform(com(rafa, get("/api/v1/me/dados")))
                .andExpect(jsonPath("$.areaDeAtendimento.length()").value(1))
                .andExpect(jsonPath("$.aparelhosComAvisos[0].plataforma").value("android"))
                .andExpect(jsonPath("$.aparelhosComAvisos[0].token").doesNotExist());

        // bico em andamento segura a exclusão dos dois lados
        mvc.perform(com(rafa, delete("/api/v1/me"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("conta_com_bicos_em_andamento"));
        mvc.perform(com(forn, delete("/api/v1/me"))).andExpect(status().isConflict());
        mvc.perform(com(admin, delete("/api/v1/me"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("admin_nao_exclui"));

        mvc.perform(com(forn, post("/api/v1/bicos/" + emAndamento + "/cancelar"))).andExpect(status().isOk());
        mvc.perform(com(rafa, delete("/api/v1/me"))).andExpect(status().isNoContent());
        mvc.perform(com(forn, delete("/api/v1/me"))).andExpect(status().isNoContent());

        // o token deixa de valer na hora; o bico aberto foi cancelado e perdeu o endereço
        mvc.perform(com(forn, get("/api/v1/me"))).andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("SELECT status FROM bico WHERE id = :b").param("b", java.util.UUID.fromString(aberto))
                .query(String.class).single()).isEqualTo("CANCELADO");
        assertThat(jdbc.sql("SELECT count(*) FROM bico WHERE endereco <> 'Endereço removido'").query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM usuario WHERE telefone IN ('5511977810001','5511977810002') OR nome IN ('Carla Souza','Rafa Santos')")
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM dispositivo_push").query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM prestador_area").query(Integer.class).single()).isZero();

        // o mesmo número pode voltar, como conta nova
        String nova = entrar("11977810001").accessToken;
        mvc.perform(com(nova, get("/api/v1/me"))).andExpect(jsonPath("$.cadastroCompleto").value(false));
    }

    @Test
    void loginRefreshERevogacaoPorReuso() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());

        // fora do modo de desenvolvimento o código nunca volta na resposta
        mvc.perform(json(post("/api/v1/auth/otp")).content("{\"telefone\":\"11944440000\"}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.codigoDev").doesNotExist());
        mvc.perform(json(post("/api/v1/auth/otp")).content("{\"telefone\":\"11944440000\"}")).andExpect(status().isTooManyRequests());
        mvc.perform(json(post("/api/v1/auth/token")).content("{\"telefone\":\"11944440000\",\"codigo\":\"000000\"}"))
                .andExpect(status().isUnauthorized());
        String codigo = otp.codigos.get("5511944440000");
        String r1 = mvc.perform(json(post("/api/v1/auth/token")).content("{\"telefone\":\"11944440000\",\"codigo\":\"" + codigo + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        // código já usado não serve de novo
        mvc.perform(json(post("/api/v1/auth/token")).content("{\"telefone\":\"11944440000\",\"codigo\":\"" + codigo + "\"}"))
                .andExpect(status().isUnauthorized());

        String rt1 = JsonPath.read(r1, "$.refreshToken");
        mvc.perform(com(JsonPath.read(r1, "$.accessToken"), get("/api/v1/me")))
                .andExpect(jsonPath("$.cadastroCompleto").value(false));

        String r2 = mvc.perform(json(post("/api/v1/auth/refresh")).content("{\"refreshToken\":\"" + rt1 + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String rt2 = JsonPath.read(r2, "$.refreshToken");
        // reuso do token antigo derruba a família inteira
        mvc.perform(json(post("/api/v1/auth/refresh")).content("{\"refreshToken\":\"" + rt1 + "\"}")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/v1/auth/refresh")).content("{\"refreshToken\":\"" + rt2 + "\"}")).andExpect(status().isUnauthorized());

        String at = JsonPath.read(r1, "$.accessToken");
        mvc.perform(com(at, post("/api/v1/me/cadastro")).content("{\"tipo\":\"ADMIN\",\"nome\":\"X\",\"consentimento\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(com(at, post("/api/v1/me/cadastro")).content("{\"tipo\":\"PRESTADOR\",\"nome\":\"X\",\"consentimento\":false}"))
                .andExpect(status().isUnprocessableEntity());
    }

    // ----- apoio -----

    record Sessao(String accessToken, String refreshToken) {}

    Sessao entrar(String telefone) throws Exception {
        mvc.perform(json(post("/api/v1/auth/otp")).content("{\"telefone\":\"" + telefone + "\"}")).andExpect(status().isAccepted());
        String codigo = otp.codigos.get("55" + telefone);
        String r = mvc.perform(json(post("/api/v1/auth/token")).content("{\"telefone\":\"" + telefone + "\",\"codigo\":\"" + codigo + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new Sessao(JsonPath.read(r, "$.accessToken"), JsonPath.read(r, "$.refreshToken"));
    }

    String cadastrar(String telefone, String tipo, String nome) throws Exception {
        String at = entrar(telefone).accessToken;
        mvc.perform(com(at, post("/api/v1/me/cadastro"))
                        .content("{\"tipo\":\"" + tipo + "\",\"nome\":\"" + nome + "\",\"consentimento\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cadastroCompleto").value(true));
        return at;
    }

    void definirArea(String at, double[] ponto, int raio) throws Exception {
        mvc.perform(com(at, put("/api/v1/prestadores/me/area"))
                        .content("{\"lat\":" + ponto[0] + ",\"lng\":" + ponto[1] + ",\"raioKm\":" + raio + "}"))
                .andExpect(status().isOk());
    }

    void registrarAparelho(String at, String token) throws Exception {
        mvc.perform(com(at, post("/api/v1/me/dispositivos")).content("{\"token\":\"" + token + "\",\"plataforma\":\"android\"}"))
                .andExpect(status().isNoContent());
    }

    static void esperar(java.util.function.BooleanSupplier condicao) throws InterruptedException {
        for (int i = 0; i < 100 && !condicao.getAsBoolean(); i++) Thread.sleep(50);
        assertThat(condicao.getAsBoolean()).as("condição não atingida em 5 s").isTrue();
    }

    String novoBico() {
        return """
                {"categoriaId":"mudanca","titulo":"Tirar entulho do terreno dos fundos","descricao":"Restos de reforma.",
                 "quantidade":3,"ajustePct":0,"data":"%s","lat":%s,"lng":%s,"cep":"04010000",
                 "bairro":"Vila Mariana","cidade":"São Paulo","endereco":"Rua Domingos de Morais, 100"}
                """.formatted(LocalDate.now().plusDays(3), VILA_MARIANA[0], VILA_MARIANA[1]);
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b) {
        return b.contentType(MediaType.APPLICATION_JSON);
    }

    static MockHttpServletRequestBuilder com(String token, MockHttpServletRequestBuilder b) {
        return json(b).header("Authorization", "Bearer " + token);
    }
}
