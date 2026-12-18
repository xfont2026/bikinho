import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Linking, Pressable, View } from "react-native";
import { api, dados } from "@/api";
import { ativarPush, useEstadoPush } from "@/notificacoes";
import { cor, fonte } from "@/tema";
import { Aviso, Botao, Cartao, Chip, Pilula, T } from "./ui";

function useAtivar() {
  const qc = useQueryClient();
  return useMutation({ mutationFn: ativarPush, onSuccess: (e) => qc.setQueryData(["push"], e) });
}

/** Convite em "Bicos perto": pergunta só quando faz sentido, e some se a pessoa disser "agora não". */
/** "contratante": textos para quem publica bicos (aceite, conclusão, contestação) em vez de bicos novos no raio. */
export function ConvitePush({ contratante }: { contratante?: boolean }) {
  const estado = useEstadoPush().data;
  const ativar = useAtivar();
  const [dispensado, setDispensado] = useState(false);
  if (estado !== "pendente" || dispensado) return null;

  return (
    <Cartao style={{ gap: 12 }}>
      <View style={{ gap: 4 }}>
        <T v="h3">{contratante ? "Saiba na hora quando alguém aceitar" : "Saiba na hora quando aparecer bico"}</T>
        <T v="sub" style={{ fontSize: 14 }}>
          {contratante ? "A gente avisa no celular quando alguém do bairro aceitar seu bico e quando o serviço for concluído."
            : "A gente avisa no celular quando surgir bico no seu raio e quando o pagamento for garantido."}
        </T>
      </View>
      <View style={{ flexDirection: "row", gap: 8, alignItems: "center" }}>
        <Botao titulo="Ativar avisos" pequeno carregando={ativar.isPending} onPress={() => ativar.mutate()} />
        <Pressable onPress={() => setDispensado(true)} hitSlop={8} accessibilityRole="button" style={{ paddingHorizontal: 8 }}>
          <T style={{ fontFamily: fonte.medio, fontSize: 14, color: cor.suave }}>Agora não</T>
        </Pressable>
      </View>
    </Cartao>
  );
}

/** Situação dos avisos no Perfil. Não aparece onde push não existe (web, simulador). */
export function AjustePush({ contratante }: { contratante?: boolean }) {
  const estado = useEstadoPush().data;
  const ativar = useAtivar();
  if (!estado || estado === "indisponivel") return null;

  return (
    <Cartao style={{ gap: 12 }}>
      <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
        <T v="h2">Avisos no celular</T>
        <Pilula cor={estado === "ativo" ? cor.verde : cor.suave} fundo={estado === "ativo" ? cor.verdeFundo : cor.linha} texto={estado === "ativo" ? "Ligados" : "Desligados"} />
      </View>
      {estado === "ativo" && !contratante && <PreferenciasAvisos />}
      {estado === "pendente" && (
        <>
          <T v="sub" style={{ fontSize: 14 }}>
            {contratante ? "Ligue para saber na hora quando alguém aceitar ou concluir seu bico." : "Ligue para saber na hora quando aparecer bico no seu raio."}
          </T>
          <Botao titulo="Ativar avisos" tipo="contorno" carregando={ativar.isPending} onPress={() => ativar.mutate()} />
        </>
      )}
      {estado === "negado" && (
        <>
          <T v="sub" style={{ fontSize: 14 }}>Os avisos do bikinho estão bloqueados nos ajustes do celular.</T>
          <Botao titulo="Abrir ajustes" tipo="contorno" onPress={() => Linking.openSettings()} />
        </>
      )}
    </Cartao>
  );
}

type Prefs = { bicosNovos: boolean; silencioInicio?: number; silencioFim?: number };

const SILENCIOS: { titulo: string; inicio?: number; fim?: number }[] = [
  { titulo: "22h às 7h", inicio: 22, fim: 7 },
  { titulo: "21h às 8h", inicio: 21, fim: 8 },
  { titulo: "Sem silêncio" },
];

/** Bicos novos liga/desliga e horário de silêncio. Pagamento garantido e dinheiro liberado avisam sempre. */
function PreferenciasAvisos() {
  const qc = useQueryClient();
  const prefs = useQuery({ queryKey: ["avisos"], queryFn: () => dados(api.GET("/api/v1/me/avisos")) });
  const salvar = useMutation({
    mutationFn: (p: Prefs) => dados(api.PUT("/api/v1/me/avisos", { body: p })),
    onSuccess: (p) => qc.setQueryData(["avisos"], p),
  });
  const p = prefs.data;
  if (!p) return null;
  const atual: Prefs = { bicosNovos: p.bicosNovos!, silencioInicio: p.silencioInicio ?? undefined, silencioFim: p.silencioFim ?? undefined };

  return (
    <View style={{ gap: 12 }}>
      <Aviso erro={salvar.error} />
      <View style={{ gap: 8 }}>
        <T v="rotulo">Bico novo no seu raio</T>
        <View style={{ flexDirection: "row", gap: 6 }}>
          <Chip titulo="Avisar" ativo={atual.bicosNovos} disabled={salvar.isPending}
            onPress={() => salvar.mutate({ ...atual, bicosNovos: true })} />
          <Chip titulo="Não avisar" ativo={!atual.bicosNovos} disabled={salvar.isPending}
            onPress={() => salvar.mutate({ ...atual, bicosNovos: false })} />
        </View>
        {atual.bicosNovos && (
          <T v="sub" style={{ fontSize: 13 }}>No máximo um aviso a cada 15 minutos. Se surgirem vários, chega um resumo.</T>
        )}
      </View>
      {atual.bicosNovos && (
        <View style={{ gap: 8 }}>
          <T v="rotulo">Silêncio</T>
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {SILENCIOS.map((o) => (
              <Chip key={o.titulo} titulo={o.titulo} disabled={salvar.isPending}
                ativo={atual.silencioInicio === o.inicio && atual.silencioFim === o.fim}
                onPress={() => salvar.mutate({ ...atual, silencioInicio: o.inicio, silencioFim: o.fim })} />
            ))}
          </View>
          <T v="sub" style={{ fontSize: 13 }}>Bicos que surgirem no silêncio chegam juntos depois. Pagamento garantido e dinheiro liberado avisam sempre.</T>
        </View>
      )}
    </View>
  );
}
