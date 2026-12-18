import { useQuery, useQueryClient } from "@tanstack/react-query";
import { reais } from "@bikinho/api-client";
import * as Clipboard from "expo-clipboard";
import { useEffect, useState } from "react";
import { ActivityIndicator, Image, View } from "react-native";
import { api, dados } from "../api";
import { cor, fonte, raio } from "../tema";
import { Folha } from "./Folha";
import { useToast } from "./Toast";
import { Botao, mensagemDeErro, T } from "./ui";

/**
 * Pix do contratante: QR Code e copia e cola. Aberta, consulta o pagamento a cada 3 s; quando o provedor confirma
 * (webhook → RETIDO), fecha sozinha e atualiza a lista. No celular, o caminho comum é copiar o código e colar no banco.
 */
export function PagamentoPix({ bicoId, aberto, onFechar }: { bicoId: string; aberto: boolean; onFechar: () => void }) {
  const qc = useQueryClient();
  const toast = useToast();
  const [copiado, setCopiado] = useState(false);
  const [gerando, setGerando] = useState(false);

  const q = useQuery({
    queryKey: ["pagamento", bicoId],
    queryFn: () => dados(api.GET("/api/v1/bicos/{id}/pagamento", { params: { path: { id: bicoId } } })),
    enabled: aberto,
    refetchInterval: (c) => (c.state.data?.status === "PENDENTE" ? 3000 : false),
  });
  const p = q.data;

  useEffect(() => {
    if (aberto && p?.status === "RETIDO") {
      toast("Pagamento confirmado. O prestador já pode começar.");
      qc.invalidateQueries({ queryKey: ["bicos"] });
      onFechar();
    }
  }, [aberto, p?.status, qc, toast, onFechar]);

  async function copiar() {
    if (!p?.pixCopiaECola) return;
    await Clipboard.setStringAsync(p.pixCopiaECola);
    setCopiado(true);
    setTimeout(() => setCopiado(false), 2500);
  }

  async function gerarNovo() {
    setGerando(true);
    try {
      await dados(api.POST("/api/v1/bicos/{id}/pagamento", { params: { path: { id: bicoId } } }));
      await q.refetch();
    } catch (e) {
      toast(mensagemDeErro(e));
    } finally {
      setGerando(false);
    }
  }

  const venceu = p?.status === "FALHOU" || (p?.pixExpiraEm != null && new Date(p.pixExpiraEm) < new Date());
  const vence = p?.pixExpiraEm ? new Date(p.pixExpiraEm).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" }) : null;

  return (
    <Folha aberta={aberto} onFechar={onFechar} titulo="Pagar com Pix"
      sub={p && !venceu ? `${reais(p.valorTotalCentavos)}${vence ? ` · vence às ${vence}` : ""}. Copie o código e cole no app do seu banco.` : undefined}>
      {!p ? <ActivityIndicator color={cor.tinta} /> : venceu ? (
        <>
          <T v="sub">Esse Pix venceu sem pagamento. Gere um novo para continuar.</T>
          <Botao titulo="Gerar novo Pix" carregando={gerando} onPress={gerarNovo} />
        </>
      ) : (
        <>
          {p.pixQrBase64 ? (
            <Image source={{ uri: `data:image/png;base64,${p.pixQrBase64}` }} accessibilityLabel="QR Code do Pix"
              style={{ width: 200, height: 200, alignSelf: "center" }} />
          ) : null}
          {p.pixCopiaECola ? (
            <View style={{ backgroundColor: cor.papel, borderRadius: raio.controle, padding: 12 }}>
              <T selectable numberOfLines={3} style={{ fontFamily: fonte.texto, fontSize: 13, color: cor.tinta2 }}>{p.pixCopiaECola}</T>
            </View>
          ) : null}
          {p.pixCopiaECola ? <Botao titulo={copiado ? "Copiado! Agora cole no banco" : "Copiar código Pix"} onPress={copiar} /> : null}
          <View style={{ flexDirection: "row", gap: 8, alignItems: "center", justifyContent: "center" }}>
            <ActivityIndicator size="small" color={cor.suave} />
            <T v="pequeno">Aguardando o pagamento…</T>
          </View>
          <Botao titulo="Pagar depois" tipo="contorno" onPress={onFechar} />
        </>
      )}
    </Folha>
  );
}
