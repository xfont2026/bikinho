import { useMutation, useQueryClient } from "@tanstack/react-query";
import { reais, type Bico } from "@bikinho/api-client";
import { Linking, Text, View } from "react-native";
import { api, dados } from "../api";
import { data, km, plural, ROTULO_STATUS, telefone } from "../formato";
import { cor, fonte } from "../tema";
import { Botao, Cartao, mensagemDeErro, T } from "./ui";
import { useToast } from "./Toast";

/** Ações que cabem ao prestador. As outras (pagar, confirmar) são do contratante, no portal. */
type Acao = "aceitar" | "desistir" | "concluir";
const BOTAO: Record<Acao, { titulo: string; tipo: "acao" | "tinta" | "contorno"; ok: string }> = {
  aceitar: { titulo: "Quero fazer", tipo: "acao", ok: "Bico reservado! Agora o contratante paga para confirmar." },
  concluir: { titulo: "Marcar concluído", tipo: "tinta", ok: "Enviado para o contratante confirmar." },
  desistir: { titulo: "Desistir", tipo: "contorno", ok: "Você desistiu. O bico voltou a ficar aberto." },
};

const COR_STATUS: Record<string, string> = {
  ABERTO: cor.azul, AGUARDANDO_PAGAMENTO: cor.ambar, ACEITO: cor.destaque, CONCLUIDO: cor.ambar, PAGO: cor.verde, CANCELADO: cor.suave,
};

export function Status({ s }: { s?: Bico["status"] }) {
  if (!s) return null;
  return (
    <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
      <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: COR_STATUS[s] }} />
      <Text style={{ fontFamily: fonte.forte, fontSize: 13, color: COR_STATUS[s] }}>{ROTULO_STATUS[s]}</Text>
    </View>
  );
}

export function BicoItem({ bico }: { bico: Bico }) {
  const qc = useQueryClient();
  const toast = useToast();
  const m = useMutation({
    mutationFn: (a: Acao) => {
      const p = { params: { path: { id: bico.id! } } };
      return a === "aceitar" ? dados(api.POST("/api/v1/bicos/{id}/aceitar", p))
        : a === "concluir" ? dados(api.POST("/api/v1/bicos/{id}/concluir", p))
          : dados(api.POST("/api/v1/bicos/{id}/desistir", p));
    },
    onSuccess: (_r, a) => { toast(BOTAO[a].ok); qc.invalidateQueries({ queryKey: ["bicos"] }); },
    onError: (e) => toast(mensagemDeErro(e)),
  });

  const acoes = (bico.acoes ?? []).filter((a): a is Acao => a in BOTAO);
  const qtd = Number(bico.quantidade ?? 0);
  const meta = [
    `${bico.categoria?.nome}, ${String(qtd).replace(".", ",")} ${plural(bico.categoria?.unidade ?? "", qtd)}`,
    `${bico.bairro}${bico.distanciaKm != null ? `, a ${km(bico.distanciaKm)}` : ""}`,
    `para ${data(bico.data)}`,
    bico.fornecedor?.nome,
  ].filter(Boolean).join("  ·  ");
  const contato = bico.endereco && (bico.status === "ACEITO" || bico.status === "CONCLUIDO");
  const fone = bico.fornecedor?.telefone;

  return (
    <Cartao style={{ gap: 10 }}>
      <View style={{ flexDirection: "row", justifyContent: "space-between", gap: 12 }}>
        <View style={{ flex: 1, gap: 4 }}>
          <T v="h3">{bico.titulo}</T>
          <Status s={bico.status} />
        </View>
        <View style={{ alignItems: "flex-end" }}>
          <T v="valor">{reais(bico.split?.prestadorRecebeCentavos)}</T>
          <T v="pequeno">você recebe</T>
        </View>
      </View>
      <T v="pequeno" style={{ fontSize: 14 }}>{meta}</T>
      {bico.descricao ? <T style={{ color: cor.tinta2, fontSize: 15 }}>{bico.descricao}</T> : null}
      {contato && (
        <View style={{ backgroundColor: cor.papel, borderRadius: 8, padding: 12, gap: 4 }}>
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
      {acoes.length > 0 && (
        <View style={{ flexDirection: "row", gap: 8, marginTop: 2 }}>
          {acoes.map((a) => (
            <Botao key={a} titulo={BOTAO[a].titulo} tipo={BOTAO[a].tipo} pequeno style={{ flex: a === "desistir" ? 0 : 1 }}
              carregando={m.isPending && m.variables === a} disabled={m.isPending} onPress={() => m.mutate(a)} />
          ))}
        </View>
      )}
    </Cartao>
  );
}
