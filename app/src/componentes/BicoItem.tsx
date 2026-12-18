import { useMutation, useQueryClient } from "@tanstack/react-query";
import { reais, type Bico } from "@bikinho/api-client";
import { useState } from "react";
import { Alert, Linking, Text, TextInput, View } from "react-native";
import { api, dados } from "../api";
import { data, dataHora, km, MOTIVO_CONTESTACAO, plural, ROTULO_STATUS, telefone } from "../formato";
import { cor, fonte, raio } from "../tema";
import { Botao, Cartao, mensagemDeErro, Picote, Pilula, T } from "./ui";
import { useToast } from "./Toast";

/** Ações que cabem ao prestador. As outras (pagar, confirmar, contestar) são do contratante, no portal. */
type Acao = "aceitar" | "desistir" | "concluir" | "responder_contestacao";
const BOTAO: Record<Acao, { titulo: string; tipo: "acao" | "azul" | "contorno"; ok: string }> = {
  aceitar: { titulo: "Quero fazer", tipo: "acao", ok: "Bico reservado! Agora o contratante paga para confirmar." },
  concluir: { titulo: "Marcar concluído", tipo: "azul", ok: "Enviado para o contratante confirmar." },
  desistir: { titulo: "Desistir", tipo: "contorno", ok: "Você desistiu. O bico voltou a ficar aberto." },
  responder_contestacao: { titulo: "Enviar resposta", tipo: "azul", ok: "Resposta enviada ao suporte." },
};

/** Mesmas cores das pílulas de status do portal. */
const STATUS: Record<string, { cor: string; fundo: string }> = {
  ABERTO: { cor: cor.destaqueEscuro, fundo: cor.suaveLaranja },
  AGUARDANDO_PAGAMENTO: { cor: cor.ambar, fundo: cor.ambarFundo },
  ACEITO: { cor: cor.azul, fundo: cor.azulFundo },
  CONCLUIDO: { cor: cor.ambar, fundo: cor.ambarFundo },
  EM_CONTESTACAO: { cor: cor.perigo, fundo: cor.perigoFundo },
  PAGO: { cor: cor.verde, fundo: cor.verdeFundo },
  CANCELADO: { cor: cor.suave, fundo: cor.linha },
};

export function Status({ s }: { s?: Bico["status"] }) {
  if (!s) return null;
  return <Pilula cor={STATUS[s].cor} fundo={STATUS[s].fundo} texto={ROTULO_STATUS[s]} />;
}

export function BicoItem({ bico }: { bico: Bico }) {
  const qc = useQueryClient();
  const toast = useToast();
  const [resposta, setResposta] = useState("");
  const pago = bico.status === "ACEITO";

  const m = useMutation({
    mutationFn: (a: Acao) => {
      const p = { params: { path: { id: bico.id! } } };
      switch (a) {
        case "aceitar": return dados(api.POST("/api/v1/bicos/{id}/aceitar", p));
        case "concluir": return dados(api.POST("/api/v1/bicos/{id}/concluir", p));
        case "desistir": return dados(api.POST("/api/v1/bicos/{id}/desistir", p));
        case "responder_contestacao":
          return dados(api.POST("/api/v1/bicos/{id}/contestacao/resposta", { ...p, body: { resposta: resposta.trim() } }));
      }
    },
    onSuccess: (_r, a) => {
      toast(a === "desistir" && pago ? "Você desistiu. O contratante recebe o dinheiro de volta." : BOTAO[a].ok);
      qc.invalidateQueries({ queryKey: ["bicos"] });
    },
    onError: (e) => toast(mensagemDeErro(e)),
  });

  function tocar(a: Acao) {
    if (a === "desistir" && pago) {
      // depois do pagamento, desistir devolve o dinheiro ao contratante: confirma antes
      return Alert.alert("Desistir do bico?", "O contratante recebe o Pix de volta e o bico volta a ficar aberto para outra pessoa.",
        [{ text: "Voltar", style: "cancel" }, { text: "Desistir", style: "destructive", onPress: () => m.mutate(a) }]);
    }
    m.mutate(a);
  }

  const acoes = (bico.acoes ?? []).filter((a): a is Acao => a in BOTAO);
  const botoes = acoes.filter((a) => a !== "responder_contestacao");
  const qtd = Number(bico.quantidade ?? 0);
  const meta = [
    `${bico.bairro}${bico.distanciaKm != null ? `, a ${km(bico.distanciaKm)}` : ""}`,
    `para ${data(bico.data)}`,
    bico.fornecedor?.nome,
  ].filter(Boolean).join("  ·  ");
  const contato = bico.endereco && (bico.status === "ACEITO" || bico.status === "CONCLUIDO" || bico.status === "EM_CONTESTACAO");
  const fone = bico.fornecedor?.telefone;
  const c = bico.contestacao;

  return (
    <Cartao style={{ padding: 0, overflow: "hidden" }}>
      <View style={{ padding: 16, gap: 10 }}>
        <View style={{ gap: 6 }}>
          <T v="h3">{bico.titulo}</T>
          <T v="pequeno">{bico.profissao?.nome ?? bico.categoria?.nome} · {String(qtd).replace(".", ",")} {plural(bico.categoria?.unidade ?? "", qtd)}</T>
        </View>
        {bico.descricao ? <T style={{ color: cor.suave, fontSize: 15 }}>{bico.descricao}</T> : null}
        <View style={{ flexDirection: "row", flexWrap: "wrap", alignItems: "center", gap: 10 }}>
          <Status s={bico.status} />
          <T style={{ fontSize: 14 }}>{meta}</T>
        </View>
        {contato && (
          <View style={{ backgroundColor: cor.suaveLaranja, borderRadius: 10, padding: 12, gap: 4 }}>
            <T style={{ fontSize: 14 }}><Text style={{ color: cor.suave }}>Endereço  </Text>{bico.endereco}</T>
            {fone && (
              <T style={{ fontSize: 14 }} onPress={() => Linking.openURL(`https://wa.me/${fone}`)}>
                <Text style={{ color: cor.suave }}>WhatsApp  </Text>
                <Text style={{ textDecorationLine: "underline", fontFamily: fonte.forte }}>{telefone(fone)}</Text>
              </T>
            )}
          </View>
        )}
        {bico.status === "AGUARDANDO_PAGAMENTO" && (
          <T v="pequeno">Esperando o contratante pagar. O endereço aparece aqui assim que o pagamento for confirmado.</T>
        )}
        {bico.prazoContestacao && (
          <T v="pequeno">O contratante confirma até {dataHora(bico.prazoContestacao)}. Sem resposta, o dinheiro é liberado sozinho.</T>
        )}
        {c && (
          <View style={{ backgroundColor: cor.perigoFundo, borderRadius: 10, padding: 12, gap: 6 }}>
            <T style={{ fontFamily: fonte.forte, fontSize: 12, color: cor.perigo, letterSpacing: 0.3 }}>
              CONTESTAÇÃO · {(MOTIVO_CONTESTACAO[c.motivo ?? ""] ?? c.motivo ?? "").toUpperCase()}
            </T>
            <T style={{ fontSize: 14 }}>“{c.descricao}”</T>
            {c.resposta ? <T style={{ fontSize: 14 }}><Text style={{ fontFamily: fonte.forte }}>Você respondeu: </Text>{c.resposta}</T> : null}
            {c.decisao ? (
              <T style={{ fontSize: 14, fontFamily: fonte.forte }}>
                {c.decisao === "LIBERADO" ? "O suporte liberou o pagamento para você." : "O suporte devolveu o pagamento ao contratante."}
                {c.observacaoSuporte ? ` ${c.observacaoSuporte}` : ""}
              </T>
            ) : <T v="pequeno">O suporte do Bikinho lê os dois lados e decide. Até lá o pagamento fica parado.</T>}
          </View>
        )}
        {acoes.includes("responder_contestacao") && (
          <View style={{ gap: 8 }}>
            <T v="rotulo">Conte o seu lado (só dá para responder uma vez)</T>
            <TextInput multiline maxLength={500} value={resposta} onChangeText={setResposta} placeholderTextColor={cor.suave}
              placeholder="O que foi combinado, o que você fez, fotos que pode mandar pelo WhatsApp…"
              style={{ minHeight: 88, borderWidth: 1.5, borderColor: cor.linha, borderRadius: raio.controle, padding: 12,
                backgroundColor: cor.superficie, fontFamily: fonte.texto, fontSize: 15, color: cor.tinta, textAlignVertical: "top" }} />
            <Botao titulo={BOTAO.responder_contestacao.titulo} tipo="azul" pequeno disabled={!resposta.trim() || m.isPending}
              carregando={m.isPending && m.variables === "responder_contestacao"} onPress={() => tocar("responder_contestacao")} />
          </View>
        )}
      </View>
      <Picote />
      <View style={{ paddingHorizontal: 16, paddingTop: 6, paddingBottom: 16, gap: 12 }}>
        <View>
          <T v="valor" style={{ fontSize: 28, lineHeight: 30 }}>{reais(bico.split?.prestadorRecebeCentavos)}</T>
          <T v="pequeno" style={{ fontSize: 12 }}>você recebe</T>
        </View>
        {botoes.length > 0 && (
          <View style={{ flexDirection: "row", gap: 8 }}>
            {botoes.map((a) => (
              <Botao key={a} titulo={BOTAO[a].titulo} tipo={BOTAO[a].tipo} pequeno style={a === "desistir" ? { flexShrink: 0, minWidth: 104 } : { flex: 1 }}
                carregando={m.isPending && m.variables === a} disabled={m.isPending} onPress={() => tocar(a)} />
            ))}
          </View>
        )}
      </View>
    </Cartao>
  );
}
