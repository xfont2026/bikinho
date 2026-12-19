package br.com.bikinho.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Ciclo completo do MVP contra um PostGIS real: cadastro, match por raio, aceite, pagamento, conclusão, confirmação. */
@SpringBootTest(properties = {"bikinho.otp.sender=teste", "bikinho.push.sender=teste", "bikinho.push.silencio-padrao=", "bikinho.limites.auth-por-minuto=0", "bikinho.limites.geral-por-minuto=0", "bikinho.admin-telefones=11900000000", "bikinho.geo.geocoder=nenhum", "bikinho.arquivos.pasta=target/arquivos-teste"})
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
    @Autowired br.com.bikinho.api.bicos.BicoService bicoService;

    @org.junit.jupiter.api.BeforeEach
    void limparBanco() {
        jdbc.sql("""
                TRUNCATE dispositivo_push, contestacao, avaliacao, pagamento, bico_evento, bico, prestador_habilidade, prestador_area,
                         refresh_token, otp_codigo, taxa, usuario CASCADE
                """).update();
        jdbc.sql("INSERT INTO taxa (comissao_prestador_pct, taxa_contratante_pct) VALUES (12, 5)").update();
        jdbc.sql("DELETE FROM profissao WHERE id LIKE 'teste-%'").update();
        push.enviados.clear();
    }

    @Test
    void profissoesDoCatalogoDoPrestadorEDoBico() throws Exception {
        String forn = cadastrar("11988881021", "FORNECEDOR", "Casa da Ana");
        String joao = cadastrar("11966665567", "PRESTADOR", "João Pereira");
        String admin = entrar("11900000000").accessToken;
        definirArea(joao, SAUDE, 8);

        // catálogo público em 8 grupos, na ordem da lista, com as 68 profissões iniciais
        mvc.perform(get("/api/v1/profissoes")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[0].nome").value("Construção e manutenção"))
                .andExpect(jsonPath("$[0].profissoes[0].id").value("pedreiro"))
                .andExpect(jsonPath("$[0].profissoes[0].categoriaId").value("obras"))
                .andExpect(jsonPath("$[7].nome").value("Educação e outros serviços"))
                .andExpect(jsonPath("$[*].profissoes[*]", org.hamcrest.Matchers.hasSize(68)));

        // várias profissões; as habilidades (categorias) passam a ser as delas
        mvc.perform(com(joao, put("/api/v1/prestadores/me/profissoes")).content("{\"profissoes\":[\"eletricista\",\"encanador\",\"diarista\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(com(joao, get("/api/v1/prestadores/me")))
                .andExpect(jsonPath("$.profissoes", org.hamcrest.Matchers.containsInAnyOrder("eletricista", "encanador", "diarista")))
                .andExpect(jsonPath("$.habilidades", org.hamcrest.Matchers.contains("eletrica", "hidraulica", "limpeza")));
        mvc.perform(com(joao, put("/api/v1/prestadores/me/profissoes")).content("{\"profissoes\":[\"astronauta\"]}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("profissao_invalida"));
        String dezesseis = jdbc.sql("SELECT string_agg('\"' || id || '\"', ',') FROM (SELECT id FROM profissao ORDER BY id LIMIT 16) p")
                .query(String.class).single();
        mvc.perform(com(joao, put("/api/v1/prestadores/me/profissoes")).content("{\"profissoes\":[" + dezesseis + "]}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("profissoes_demais"));
        // a tentativa recusada não mexeu no que estava salvo
        mvc.perform(com(joao, get("/api/v1/prestadores/me"))).andExpect(jsonPath("$.profissoes.length()").value(3));

        // bico com profissão: precisa ser da mesma categoria e aparece para quem tem a habilidade
        String eletrica = novoBico().replace("\"categoriaId\":\"mudanca\"", "\"categoriaId\":\"eletrica\",\"profissaoId\":\"eletricista\"");
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico().replace("\"categoriaId\":\"mudanca\"",
                        "\"categoriaId\":\"mudanca\",\"profissaoId\":\"eletricista\"")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("profissao_fora_da_categoria"));
        mvc.perform(com(forn, post("/api/v1/bicos")).content(eletrica))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoria.id").value("eletrica"))
                .andExpect(jsonPath("$.profissao.nome").value("Eletricista"));
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.profissao").doesNotExist());
        mvc.perform(com(joao, get("/api/v1/bicos/proximos").param("somenteHabilidades", "true")))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].profissao.id").value("eletricista"));

        // admin cria e desativa profissões sem mexer no código; só admin
        String nova = "{\"id\":\"teste-podador\",\"nome\":\"Podador de árvores\",\"categoriaId\":\"jardim\",\"ordem\":7}";
        mvc.perform(com(joao, post("/api/v1/admin/profissoes")).content(nova)).andExpect(status().isForbidden());
        mvc.perform(com(admin, post("/api/v1/admin/profissoes")).content(nova))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ativa").value(true));
        mvc.perform(com(admin, post("/api/v1/admin/profissoes")).content(nova)).andExpect(status().isConflict());
        mvc.perform(com(admin, post("/api/v1/admin/profissoes")).content(nova.replace("teste-podador", "teste-x").replace("jardim", "nao-existe")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/v1/profissoes"))
                .andExpect(jsonPath("$[*].profissoes[?(@.id == 'teste-podador')].nome").value("Podador de árvores"));
        mvc.perform(com(joao, put("/api/v1/prestadores/me/profissoes")).content("{\"profissoes\":[\"eletricista\",\"teste-podador\"]}"))
                .andExpect(status().isOk());
        mvc.perform(com(admin, get("/api/v1/admin/profissoes")))
                .andExpect(jsonPath("$[?(@.id == 'teste-podador')].prestadores").value(1));
        mvc.perform(com(admin, put("/api/v1/admin/profissoes/teste-podador"))
                        .content(nova.replace("}", ",\"ativa\":false}")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativa").value(false));
        mvc.perform(get("/api/v1/profissoes"))
                .andExpect(jsonPath("$[*].profissoes[?(@.id == 'teste-podador')]").isEmpty());
        mvc.perform(com(joao, put("/api/v1/prestadores/me/profissoes")).content("{\"profissoes\":[\"teste-podador\"]}"))
                .andExpect(status().isUnprocessableEntity());

        // categoria ganha grupo pelo admin e o catálogo público acompanha
        mvc.perform(com(admin, get("/api/v1/admin/categorias")))
                .andExpect(jsonPath("$[?(@.id == 'eletrica')].grupo").value("Construção e manutenção"));
    }

    @Test
    void perfilProfissionalComFotosCertificadosEDisponibilidade() throws Exception {
        String forn = cadastrar("11988881031", "FORNECEDOR", "Casa da Ana");
        String joao = cadastrar("11966665577", "PRESTADOR", "João da Silva Pereira");
        String rafa = cadastrar("11966665578", "PRESTADOR", "Rafa Souza");
        String admin = entrar("11900000000").accessToken;
        UUID joaoId = jdbc.sql("SELECT id FROM usuario WHERE nome = 'João da Silva Pereira'").query(UUID.class).single();
        UUID fornId = jdbc.sql("SELECT id FROM usuario WHERE nome = 'Casa da Ana'").query(UUID.class).single();
        definirArea(joao, SAUDE, 8);
        definirArea(rafa, SAUDE, 8);

        // sem nada preenchido: vazio e disponível
        mvc.perform(com(joao, get("/api/v1/prestadores/me")))
                .andExpect(jsonPath("$.profissional.disponivel").value(true))
                .andExpect(jsonPath("$.profissional.foto").doesNotExist())
                .andExpect(jsonPath("$.profissional.portfolio.length()").value(0));
        mvc.perform(com(joao, put("/api/v1/prestadores/me/apresentacao"))
                        .content("{\"apresentacao\":\"  Eletricista há 10 anos, NR-10.  \",\"anosExperiencia\":10}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.apresentacao").value("Eletricista há 10 anos, NR-10."));
        mvc.perform(com(joao, put("/api/v1/prestadores/me/apresentacao")).content("{\"anosExperiencia\":99}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(com(forn, put("/api/v1/prestadores/me/apresentacao")).content("{\"anosExperiencia\":1}"))
                .andExpect(status().isForbidden());

        // foto: chega com EXIF (GPS), sai reduzida e sem metadado nenhum
        byte[] comGps = jpegComExif(1200, 900);
        String foto = JsonPath.read(mvc.perform(enviar(joao, HttpMethod.PUT, "/api/v1/prestadores/me/foto", comGps, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.largura").value(800)).andExpect(jsonPath("$.altura").value(600))
                .andReturn().getResponse().getContentAsString(), "$.id");
        byte[] servida = mvc.perform(get("/api/v1/arquivos/" + foto)).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(servida, java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain("Exif").doesNotContain("GPS-SECRETO");
        // trocar a foto apaga a anterior
        String foto2 = JsonPath.read(mvc.perform(enviar(joao, HttpMethod.PUT, "/api/v1/prestadores/me/foto", png(300, 300), null))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(get("/api/v1/arquivos/" + foto)).andExpect(status().isNotFound());
        mvc.perform(enviar(joao, HttpMethod.PUT, "/api/v1/prestadores/me/foto", "<svg onload=alert(1)>".getBytes(), null))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigo").value("imagem_invalida"));
        // PDF não serve de foto
        mvc.perform(enviar(joao, HttpMethod.POST, "/api/v1/prestadores/me/portfolio", "%PDF-1.4 teste".getBytes(), null))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(enviar(joao, HttpMethod.POST, "/api/v1/prestadores/me/portfolio", png(2400, 1200), "Quadro de luz novo"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.largura").value(1600)).andExpect(jsonPath("$.titulo").value("Quadro de luz novo"));
        String cert = JsonPath.read(mvc.perform(enviar(joao, HttpMethod.POST, "/api/v1/prestadores/me/certificados", "%PDF-1.4 curso".getBytes(), "NR-10 Senai"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.conteudoTipo").value("application/pdf"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(enviar(joao, HttpMethod.POST, "/api/v1/prestadores/me/certificados", "%PDF-1.4 curso".getBytes(), null))
                .andExpect(status().is4xxClientError());

        // certificado: só o dono e o admin abrem; os outros nem sabem que existe
        mvc.perform(get("/api/v1/arquivos/" + cert)).andExpect(status().isNotFound());
        mvc.perform(com(forn, get("/api/v1/arquivos/" + cert))).andExpect(status().isNotFound());
        mvc.perform(com(joao, get("/api/v1/arquivos/" + cert))).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")));
        mvc.perform(com(admin, get("/api/v1/arquivos/" + cert))).andExpect(status().isOk());

        // perfil para quem contrata: nome curto, sem telefone, certificado só com o título e "não conferido"
        mvc.perform(com(forn, get("/api/v1/prestadores/" + joaoId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("João P."))
                .andExpect(jsonPath("$.foto").value(foto2))
                .andExpect(jsonPath("$.anosExperiencia").value(10))
                .andExpect(jsonPath("$.portfolio.length()").value(1))
                .andExpect(jsonPath("$.certificados[0].titulo").value("NR-10 Senai"))
                .andExpect(jsonPath("$.certificados[0].conferido").value(false))
                .andExpect(jsonPath("$.certificados[0].id").doesNotExist())
                .andExpect(jsonPath("$.telefone").doesNotExist());
        mvc.perform(get("/api/v1/prestadores/" + joaoId)).andExpect(status().isUnauthorized());
        mvc.perform(com(joao, get("/api/v1/prestadores/" + fornId))).andExpect(status().isNotFound());

        // sem agenda: não recebe aviso de bico novo; quem está disponível recebe
        mvc.perform(com(joao, put("/api/v1/prestadores/me/disponibilidade")).content("{\"disponivel\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.disponivel").value(false));
        registrarAparelho(joao, "ExponentPushToken[joaoAAAAAAAAAAAA]");
        registrarAparelho(rafa, "ExponentPushToken[rafaBBBBBBBBBBBB]");
        mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico())).andExpect(status().isCreated());
        esperar(() -> push.para("ExponentPushToken[rafaBBBBBBBBBBBB]").size() == 1);
        assertThat(push.para("ExponentPushToken[joaoAAAAAAAAAAAA]")).isEmpty();
        mvc.perform(com(forn, get("/api/v1/prestadores/" + joaoId))).andExpect(jsonPath("$.disponivel").value(false));

        // exportação LGPD lista os arquivos; exclusão da conta apaga tudo, inclusive do armazenamento
        mvc.perform(com(joao, get("/api/v1/me/dados"))).andExpect(jsonPath("$.arquivos.length()").value(3));
        String chave = jdbc.sql("SELECT chave FROM arquivo WHERE id = ?").param(UUID.fromString(cert)).query(String.class).single();
        assertThat(java.nio.file.Files.exists(java.nio.file.Path.of("target/arquivos-teste", chave))).isTrue();
        mvc.perform(com(joao, delete("/api/v1/me"))).andExpect(status().is2xxSuccessful());
        assertThat(jdbc.sql("SELECT count(*) FROM arquivo WHERE dono_id = ?").param(joaoId).query(Integer.class).single()).isZero();
        assertThat(java.nio.file.Files.exists(java.nio.file.Path.of("target/arquivos-teste", chave))).isFalse();
        mvc.perform(get("/api/v1/arquivos/" + foto2)).andExpect(status().isNotFound());
    }

    org.springframework.test.web.servlet.RequestBuilder enviar(String token, HttpMethod metodo, String url, byte[] dados, String titulo) {
        var b = multipart(metodo, url).file(new org.springframework.mock.web.MockMultipartFile("arquivo", "arquivo", "application/octet-stream", dados));
        if (titulo != null) b.param("titulo", titulo);
        return b.header("Authorization", "Bearer " + token);
    }

    static byte[] png(int w, int h) throws Exception {
        var img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setColor(java.awt.Color.BLUE);
        g.fillRect(0, 0, w / 2, h);
        g.dispose();
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    /** JPEG com um segmento EXIF (APP1) logo depois do SOI, como sai de um celular com localização ligada. */
    static byte[] jpegComExif(int w, int h) throws Exception {
        var img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "jpeg", out);
        byte[] jpeg = out.toByteArray();
        byte[] carga = "Exif\0\0GPS-SECRETO -23.589,-46.634".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        var r = new java.io.ByteArrayOutputStream();
        r.write(jpeg, 0, 2);
        r.write(new byte[] {(byte) 0xFF, (byte) 0xE1, (byte) ((carga.length + 2) >> 8), (byte) (carga.length + 2)});
        r.write(carga);
        r.write(jpeg, 2, jpeg.length - 2);
        return r.toByteArray();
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
                .andExpect(jsonPath("$.length()").value(22))
                .andExpect(jsonPath("$[21].id").value("outros"))       // "Outros serviços" sempre por último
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
        // pago, antes da data: ainda dá para cancelar (com estorno), mas não para contestar
        mvc.perform(com(forn, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.contains("cancelar")))
                .andExpect(jsonPath("$.prazoCancelamento").exists());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/contestar")).content("{\"motivo\":\"NAO_COMPARECEU\",\"descricao\":\"x\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("contestacao_indisponivel"));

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
    void naVesperaSoOSuporteCancelaEEstornaOContratante() throws Exception {
        String forn = cadastrar("11977770011", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977770012", "PRESTADOR", "Rafa Santos");
        String admin = entrar("11900000000").accessToken;
        definirArea(rafa, VILA_MARIANA, 5);
        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico(1)))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().isCreated());

        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("cancelamento_fora_do_prazo"));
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

    /** Bico pago por "forn" e aceito por "prest" (área na Vila Mariana); devolve o id. */
    String bicoPago(String forn, String prest, int diasAte) throws Exception {
        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico(diasAte)))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(prest, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(jsonPath("$.status").value("RETIDO"));
        return id;
    }

    @Test
    void depoisDePagoFornecedorCancelaComAntecedenciaEPrestadorPodeDesistir() throws Exception {
        String forn = cadastrar("11977790001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977790002", "PRESTADOR", "Rafa Santos");
        definirArea(rafa, VILA_MARIANA, 5);

        // fornecedor cancela 3 dias antes: estorno integral
        String id = bicoPago(forn, rafa, 3);
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(status().isForbidden());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/cancelar"))).andExpect(jsonPath("$.status").value("CANCELADO"));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(jsonPath("$.status").value("ESTORNADO"));

        // prestador desiste depois do pagamento: estorno e o bico volta a ficar aberto para outro prestador
        String outro = bicoPago(forn, rafa, 3);
        mvc.perform(com(rafa, get("/api/v1/bicos/" + outro)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.contains("concluir", "desistir")));
        mvc.perform(com(forn, post("/api/v1/bicos/" + outro + "/recusar-prestador"))).andExpect(status().isForbidden());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + outro + "/desistir")))
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.prestador").doesNotExist());
        mvc.perform(com(forn, get("/api/v1/bicos/" + outro + "/pagamento"))).andExpect(jsonPath("$.status").value("ESTORNADO"));
        mvc.perform(com(rafa, post("/api/v1/bicos/" + outro + "/aceitar"))).andExpect(jsonPath("$.status").value("AGUARDANDO_PAGAMENTO"));
        mvc.perform(com(forn, post("/api/v1/bicos/" + outro + "/pagamento"))).andExpect(status().isCreated());
    }

    @Test
    void contestacaoParaOBicoEOSuporteDecide() throws Exception {
        String forn = cadastrar("11977791001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977791002", "PRESTADOR", "Rafa Santos");
        String intruso = cadastrar("11977791003", "PRESTADOR", "Zé Intruso");
        String admin = entrar("11900000000").accessToken;
        definirArea(rafa, VILA_MARIANA, 5);
        String contestacao = "{\"motivo\":\"SERVICO_INCOMPLETO\",\"descricao\":\"Ficou metade do entulho.\"}";

        // concluído → contestado → estornado
        String id = bicoPago(forn, rafa, 3);
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/concluir"))).andExpect(status().isOk());
        mvc.perform(com(forn, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.contains("confirmar", "contestar")))
                .andExpect(jsonPath("$.prazoContestacao").exists());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/contestar")).content(contestacao)).andExpect(status().isForbidden());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/contestar")).content("{\"motivo\":\"INVENTADO\",\"descricao\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/contestar")).content(contestacao))
                .andExpect(jsonPath("$.status").value("EM_CONTESTACAO"))
                .andExpect(jsonPath("$.contestacao.motivo").value("SERVICO_INCOMPLETO"))
                .andExpect(jsonPath("$.acoes.length()").value(0));
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/confirmar")).content("{\"nota\":5}")).andExpect(status().isConflict());

        // a confirmação automática não mexe em bico contestado
        jdbc.sql("UPDATE bico SET concluido_em = now() - interval '5 days' WHERE id = ?").param(java.util.UUID.fromString(id)).update();
        bicoService.confirmarAutomaticamente(java.util.UUID.fromString(id));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id))).andExpect(jsonPath("$.status").value("EM_CONTESTACAO"));

        mvc.perform(com(rafa, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.contains("responder_contestacao")))
                .andExpect(jsonPath("$.contestacao.descricao").value("Ficou metade do entulho."));
        mvc.perform(com(intruso, post("/api/v1/bicos/" + id + "/contestacao/resposta")).content("{\"resposta\":\"x\"}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/contestacao/resposta")).content("{\"resposta\":\"Levei tudo que cabia na caçamba.\"}"))
                .andExpect(jsonPath("$.contestacao.resposta").value("Levei tudo que cabia na caçamba."))
                .andExpect(jsonPath("$.acoes.length()").value(0));
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/contestacao/resposta")).content("{\"resposta\":\"de novo\"}"))
                .andExpect(status().isConflict());

        mvc.perform(com(admin, get("/api/v1/admin/bicos")))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].contestacao.resposta").value("Levei tudo que cabia na caçamba."));
        mvc.perform(com(forn, post("/api/v1/admin/bicos/" + id + "/contestacao/decisao")).content("{\"decisao\":\"LIBERAR\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + id + "/contestacao/decisao"))
                .content("{\"decisao\":\"ESTORNAR\",\"observacao\":\"Fotos mostram o serviço pela metade.\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(com(forn, get("/api/v1/bicos/" + id)))
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.contestacao.decisao").value("ESTORNADO"));
        mvc.perform(com(forn, get("/api/v1/bicos/" + id + "/pagamento"))).andExpect(jsonPath("$.status").value("ESTORNADO"));
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + id + "/contestacao/decisao")).content("{\"decisao\":\"LIBERAR\"}"))
                .andExpect(status().isConflict());

        // pago, data passou sem conclusão → "não compareceu" → suporte libera
        String sumiu = bicoPago(forn, rafa, 3);
        mvc.perform(com(forn, post("/api/v1/bicos/" + sumiu + "/contestar")).content(contestacao)).andExpect(status().isConflict());
        // "ontem" no fuso da API (São Paulo), não no do banco: entre 21h e 0h de Brasília o UTC já é o dia seguinte
        var ontem = java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).minusDays(1);
        jdbc.sql("UPDATE bico SET data = ? WHERE id = ?").params(ontem, java.util.UUID.fromString(sumiu)).update();
        mvc.perform(com(forn, get("/api/v1/bicos/" + sumiu)))
                .andExpect(jsonPath("$.acoes").value(org.hamcrest.Matchers.contains("contestar")));
        mvc.perform(com(forn, post("/api/v1/bicos/" + sumiu + "/contestar"))
                        .content("{\"motivo\":\"NAO_COMPARECEU\",\"descricao\":\"Esperei a manhã toda.\"}"))
                .andExpect(jsonPath("$.status").value("EM_CONTESTACAO"));
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + sumiu + "/contestacao/decisao")).content("{\"decisao\":\"LIBERAR\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(com(forn, get("/api/v1/bicos/" + sumiu))).andExpect(jsonPath("$.status").value("PAGO"));
        mvc.perform(com(forn, get("/api/v1/bicos/" + sumiu + "/pagamento"))).andExpect(jsonPath("$.status").value("LIBERADO"));
    }

    @Test
    void pushParaOContratanteQuandoPrecisaAgirOuOdinheiroMuda() throws Exception {
        String forn = cadastrar("11977781001", "FORNECEDOR", "Carla Souza");
        String rafa = cadastrar("11977781002", "PRESTADOR", "Rafa Santos");
        String admin = entrar("11900000000").accessToken;
        definirArea(rafa, VILA_MARIANA, 5);
        String tCarla = "ExponentPushToken[carlaAAAAAAAAAAA]";
        registrarAparelho(forn, tCarla);

        String id = JsonPath.read(mvc.perform(com(forn, post("/api/v1/bicos")).content(novoBico()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/aceitar"))).andExpect(status().isOk());
        esperar(() -> push.para(tCarla).size() == 1);
        var aceite = push.para(tCarla).getFirst().push();
        assertThat(aceite.titulo()).isEqualTo("Rafa quer fazer seu bico");
        assertThat(aceite.corpo()).contains("R$ 157,50");
        assertThat(aceite.dados()).containsEntry("tela", "meus-bicos").containsEntry("bicoId", id);

        // o que a própria contratante faz (pagar) não vira aviso para ela
        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/pagamento"))).andExpect(status().isCreated());
        mvc.perform(com(rafa, post("/api/v1/bicos/" + id + "/concluir"))).andExpect(status().isOk());
        esperar(() -> push.para(tCarla).size() == 2);
        assertThat(push.para(tCarla).get(1).push().titulo()).isEqualTo("Serviço concluído?");

        mvc.perform(com(forn, post("/api/v1/bicos/" + id + "/contestar")).content("{\"motivo\":\"OUTRO\",\"descricao\":\"x\"}"))
                .andExpect(status().isOk());
        mvc.perform(com(admin, post("/api/v1/admin/bicos/" + id + "/contestacao/decisao")).content("{\"decisao\":\"ESTORNAR\"}"))
                .andExpect(status().is2xxSuccessful());
        esperar(() -> push.para(tCarla).size() == 3);
        assertThat(push.para(tCarla).get(2).push().corpo()).contains("devolveu o pagamento");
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
        return novoBico(3);
    }

    String novoBico(int diasAte) {
        return """
                {"categoriaId":"mudanca","titulo":"Tirar entulho do terreno dos fundos","descricao":"Restos de reforma.",
                 "quantidade":3,"ajustePct":0,"data":"%s","lat":%s,"lng":%s,"cep":"04010000",
                 "bairro":"Vila Mariana","cidade":"São Paulo","endereco":"Rua Domingos de Morais, 100"}
                """.formatted(LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(diasAte), VILA_MARIANA[0], VILA_MARIANA[1]);
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b) {
        return b.contentType(MediaType.APPLICATION_JSON);
    }

    static MockHttpServletRequestBuilder com(String token, MockHttpServletRequestBuilder b) {
        return json(b).header("Authorization", "Bearer " + token);
    }
}
