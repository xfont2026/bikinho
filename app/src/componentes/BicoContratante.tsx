import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ErroApi, reais, type Bico } from "@bikinho/api-client";
import { useState } from "react";
import { Alert, Linking, Pressable, Text, TextInput, View } from "react-native";
import { api, dados } from "../api";
import { data, dataHora, MOTIVO_CONTESTACAO, plural, telefone } from "../formato";
import { cor, fonte, raio } from "../tema";
import { Status } from "./BicoItem";
import { Folha } from "./Folha";
import { PagamentoPix } from "./PagamentoPix";
import { useToast } from "./Toast";
import { Botao, Cartao, mensagemDeErro, Picote, T } from "./ui";

/** Ações do contratante. Os botões vêm de `acoes` da API; o app não decide o que é permitido. */
type Acao = "pagar" | "recusar_prestador" | "cancelar" | "confirmar" | "contestar";
type Corpo = { nota: number; comentario?: string } | { motivo: string; descricao: string };

const BOTAO: Record<Acao, { titulo: string; tipo: "acao" | "azul" | "contorno" | "perigo"; ok: string }> = {
  pagar: { titulo: "Pagar com Pix", tipo: "acao", ok: "Pagamento confirmado." },
  confirmar: { titulo: "Confirmar e avaliar", tipo: "azul", ok: "Pagamento liberado. Obrigado pela avaliação!" },
  recusar_prestador: { titulo: "Recusar", tipo: "contorno", ok: "Prestador recusado. O bico voltou a ficar aberto." },
  contestar: { titulo: "Contestar", tipo: "perigo", ok: "Contestação enviada. O pagamento fica parado até o suporte decidir." },
  cancelar: { titulo: "Cancelar", tipo: "perigo", ok: "Bico cancelado." },
};

async function executar(id: string, acao: Acao, corpo?: Corpo) {
  const p = { params: { path: { id } } };
  switch (acao) {
    case "pagar": return dados(api.POST("/api/v1/bicos/{id}/pagamento", p));
    case "recusar_prestador": return dados(api.POST("/api/v1/bicos/{id}/recusar-prestador", p));
    case "cancelar": return dados(api.POST("/api/v1/bicos/{id}/cancelar", p));
    case "confirmar": return dados(api.POST("/api/v1/bicos/{id}/confirmar", { ...p, body: corpo as { nota: number; comentario?: string } }));
    case "contestar":
      return dados(api.POST("/api/v1/bicos/{id}/contestar", { ...p, body: corpo as { motivo: "OUTRO"; descricao: string } }));
  }
}

export function BicoContratante({ bico }: { bico: Bico }) {
  const qc = useQueryClient();
  const toast = useToast();
  const [pix, setPix] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [contestando, setContestando] = useState(false);
  const [nota, setNota] = useState(5);
  const [comentario, setComentario] = useState("");
  const [motivo, setMotivo] = useState(bico.status === "ACEITO" ? "NAO_COMPARECEU" : "SERVICO_INCOMPLETO");
  const [descricao, setDescricao] = useState("");
  const pago = bico.status === "ACEITO";

  const m = useMutation({
    mutationFn: (v: { acao: Acao; corpo?: Corpo }) => executar(bico.id!, v.acao, v.corpo),
    onSuccess: (r, v) => {
      // Pix: nasce pendente; a confirmação chega pelo webhook enquanto o QR fica aberto
      if (v.acao === "pagar" && (r as { status?: string }).status === "PENDENTE") return setPix(true);
      toast(pago && v.acao === "cancelar" ? "Bico cancelado. O Pix volta para você em instantes." : BOTAO[v.acao].ok);
      setConfirmando(false);
      setContestando(false);
      qc.invalidateQueries({ queryKey: ["bicos"] });
    },
    onError: (e, v) => {
      if (v.acao === "pagar" && e instanceof ErroApi && e.problema.codigo === "pagamento_em_andamento") return setPix(true);
      toast(mensagemDeErro(e));
    },
  });

  function tocar(a: Acao) {
    if (a === "confirmar") return setConfirmando(true);
    if (a === "contestar") return setContestando(true);
    if (a === "cancelar") {
      return Alert.alert("Cancelar o bico?", pago ? "O Pix volta inteiro para você e o prestador é avisado." : "Ele sai da lista dos prestadores.",
        [{ text: "Voltar", style: "cancel" }, { text: "Cancelar bico", style: "destructive", onPress: () => m.mutate({ acao: a }) }]);
    }
    if (a === "recusar_prestador") {
      return Alert.alert("Recusar o prestador?", "O bico volta a ficar aberto para outra pessoa do bairro.",
        [{ text: "Voltar", style: "cancel" }, { text: "Recusar", style: "destructive", onPress: () => m.mutate({ acao: a }) }]);
    }
    m.mutate({ acao: a });
  }

  const acoes = (bico.acoes ?? []).filter((a): a is Acao => a in BOTAO);
  const qtd = Number(bico.quantidade ?? 0);
  const s = bico.split;
  const contato = bico.prestador?.telefone && ["ACEITO", "CONCLUIDO", "EM_CONTESTACAO"].includes(bico.status ?? "");
  const fone = bico.prestador?.telefone;
  const c = bico.contestacao;
  const principais: Acao[] = acoes.filter((a) => a === "pagar" || a === "confirmar");
  const secundarias = acoes.filter((a) => !principais.includes(a));

  return (
    <Cartao style={{ padding: 0, overflow: "hidden" }}>
      <View style={{ padding: 16, gap: 10 }}>
        <View style={{ gap: 6 }}>
          <T v="h3">{bico.titulo}</T>
          <T v="pequeno">{bico.profissao?.nome ?? bico.categoria?.nome} · {String(qtd).replace(".", ",")} {plural(bico.categoria?.unidade ?? "", qtd)}</T>
        </View>
        <View style={{ flexDirection: "row", flexWrap: "wrap", alignItems: "center", gap: 10 }}>
          <Status s={bico.status} />
          <T style={{ fontSize: 14 }}>{bico.bairro}  ·  para {data(bico.data)}</T>
        </View>
        {bico.prestador && (
          <T style={{ fontSize: 14, color: cor.suave }}>
            Prestador: <Text style={{ color: cor.tinta, fontFamily: fonte.forte }}>{bico.prestador.nome}</Text>
            {bico.nota != null ? `  ·  ★ ${bico.nota}/5` : ""}
          </T>
        )}
        {bico.status === "ABERTO" && <T v="pequeno">Esperando alguém do bairro aceitar. Você recebe um aviso quando acontecer.</T>}
        {bico.status === "AGUARDANDO_PAGAMENTO" && (
          <T v="pequeno">{bico.prestador?.nome?.split(" ")[0]} quer fazer. Pague o Pix para confirmar; o endereço e o WhatsApp aparecem para os dois.</T>
        )}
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
        {bico.prazoCancelamento && acoes.includes("cancelar") && (
          <T v="pequeno">Cancelamento com Pix de volta até {dataHora(bico.prazoCancelamento)}.</T>
        )}
        {bico.prazoContestacao && (
          <T v="pequeno">Confirme ou conteste até {dataHora(bico.prazoContestacao)}. Depois disso o pagamento é liberado sozinho.</T>
        )}
        {c && (
          <View style={{ backgroundColor: cor.perigoFundo, borderRadius: 10, padding: 12, gap: 6 }}>
            <T style={{ fontFamily: fonte.forte, fontSize: 12, color: cor.perigo, letterSpacing: 0.3 }}>
              CONTESTAÇÃO · {(MOTIVO_CONTESTACAO[c.motivo ?? ""] ?? c.motivo ?? "").toUpperCase()}
            </T>
            <T style={{ fontSize: 14 }}>“{c.descricao}”</T>
            <T style={{ fontSize: 14 }}>
              <Text style={{ fontFamily: fonte.forte }}>Prestador: </Text>{c.resposta ?? "ainda não respondeu."}
            </T>
            {c.decisao ? (
              <T style={{ fontSize: 14, fontFamily: fonte.forte }}>
                {c.decisao === "LIBERADO" ? "O suporte liberou o pagamento ao prestador." : "O suporte devolveu o pagamento para você."}
                {c.observacaoSuporte ? ` ${c.observacaoSuporte}` : ""}
              </T>
            ) : <T v="pequeno">O suporte do Bikinho analisa e decide. Até lá o pagamento fica parado.</T>}
          </View>
        )}
      </View>
      <Picote />
      <View style={{ paddingHorizontal: 16, paddingTop: 6, paddingBottom: 16, gap: 12 }}>
        <View>
          <T v="valor" style={{ fontSize: 28, lineHeight: 30 }}>{reais(s?.contratantePagaCentavos)}</T>
          <T v="pequeno" style={{ fontSize: 12 }}>você paga, com taxa</T>
        </View>
        {principais.map((a) => (
          <Botao key={a} titulo={BOTAO[a].titulo} tipo={BOTAO[a].tipo} pequeno
            carregando={m.isPending && m.variables?.acao === a} disabled={m.isPending} onPress={() => tocar(a)} />
        ))}
        {secundarias.length > 0 && (
          <View style={{ flexDirection: "row", gap: 8, flexWrap: "wrap" }}>
            {secundarias.map((a) => (
              <Botao key={a} titulo={BOTAO[a].titulo} tipo={BOTAO[a].tipo} pequeno style={{ flexShrink: 0, minWidth: 104 }}
                carregando={m.isPending && m.variables?.acao === a} disabled={m.isPending} onPress={() => tocar(a)} />
            ))}
          </View>
        )}
      </View>

      {acoes.includes("pagar") && <PagamentoPix bicoId={bico.id!} aberto={pix} onFechar={() => setPix(false)} />}

      <Folha aberta={confirmando} onFechar={() => setConfirmando(false)} titulo="Confirmar serviço"
        sub={`${bico.titulo} · ${bico.prestador?.nome ?? ""}. Ao confirmar, ${reais(s?.prestadorRecebeCentavos)} vão para o prestador.`}>
        <T v="rotulo">Como foi o serviço?</T>
        <View style={{ flexDirection: "row", gap: 6 }} accessibilityRole="radiogroup">
          {[1, 2, 3, 4, 5].map((n) => (
            <Pressable key={n} onPress={() => setNota(n)} hitSlop={6} accessibilityRole="radio" accessibilityState={{ checked: nota === n }}
              accessibilityLabel={`${n} de 5`}>
              <Text style={{ fontSize: 34, color: n <= nota ? "#f2b400" : cor.linha }}>★</Text>
            </Pressable>
          ))}
        </View>
        <TextInput multiline maxLength={300} value={comentario} onChangeText={setComentario} placeholder="Comentário (opcional)"
          placeholderTextColor={cor.suave} style={entrada} />
        <Botao titulo="Confirmar e liberar pagamento" tipo="azul" carregando={m.isPending}
          onPress={() => m.mutate({ acao: "confirmar", corpo: { nota, comentario: comentario.trim() || undefined } })} />
      </Folha>

      <Folha aberta={contestando} onFechar={() => setContestando(false)} titulo="Contestar o bico"
        sub={`O pagamento de ${reais(s?.contratantePagaCentavos)} fica parado. O prestador pode responder, e o suporte decide se libera para ele ou devolve para você.`}>
        <View style={{ gap: 8 }} accessibilityRole="radiogroup">
          {(bico.status === "ACEITO" ? ["NAO_COMPARECEU", "OUTRO"] : ["SERVICO_INCOMPLETO", "SERVICO_MAL_FEITO", "OUTRO"]).map((k) => (
            <Pressable key={k} onPress={() => setMotivo(k)} accessibilityRole="radio" accessibilityState={{ checked: motivo === k }}
              style={{ padding: 12, borderRadius: 10, borderWidth: 1.5, borderColor: motivo === k ? cor.destaque : cor.linha,
                backgroundColor: motivo === k ? cor.suaveLaranja : cor.superficie }}>
              <T style={{ fontSize: 15, fontFamily: motivo === k ? fonte.forte : fonte.texto }}>{MOTIVO_CONTESTACAO[k]}</T>
            </Pressable>
          ))}
        </View>
        <TextInput multiline maxLength={500} value={descricao} onChangeText={setDescricao} placeholderTextColor={cor.suave}
          placeholder="O que aconteceu: o que foi combinado, o que foi feito, o que faltou." style={entrada} />
        <Botao titulo="Enviar contestação" carregando={m.isPending} disabled={!descricao.trim()}
          onPress={() => m.mutate({ acao: "contestar", corpo: { motivo, descricao: descricao.trim() } })} />
      </Folha>
    </Cartao>
  );
}

const entrada = {
  minHeight: 88, borderWidth: 1.5, borderColor: cor.linha, borderRadius: raio.controle, padding: 12,
  backgroundColor: cor.superficie, fontFamily: fonte.texto, fontSize: 15, color: cor.tinta, textAlignVertical: "top" as const,
};
