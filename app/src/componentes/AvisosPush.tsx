import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Linking, Pressable, View } from "react-native";
import { ativarPush, useEstadoPush } from "@/notificacoes";
import { cor, fonte } from "@/tema";
import { Botao, Cartao, Ponto, T } from "./ui";

function useAtivar() {
  const qc = useQueryClient();
  return useMutation({ mutationFn: ativarPush, onSuccess: (e) => qc.setQueryData(["push"], e) });
}

/** Convite em "Bicos perto": pergunta só quando faz sentido, e some se a pessoa disser "agora não". */
export function ConvitePush() {
  const estado = useEstadoPush().data;
  const ativar = useAtivar();
  const [dispensado, setDispensado] = useState(false);
  if (estado !== "pendente" || dispensado) return null;

  return (
    <Cartao style={{ gap: 12 }}>
      <View style={{ gap: 4 }}>
        <T v="h3">Saiba na hora quando aparecer bico</T>
        <T v="sub" style={{ fontSize: 14 }}>A gente avisa no celular quando surgir bico no seu raio e quando o pagamento for garantido.</T>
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
export function AjustePush() {
  const estado = useEstadoPush().data;
  const ativar = useAtivar();
  if (!estado || estado === "indisponivel") return null;

  return (
    <Cartao style={{ gap: 12 }}>
      <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
        <T v="h2">Avisos no celular</T>
        <Ponto cor={estado === "ativo" ? cor.verde : cor.suave} texto={estado === "ativo" ? "Ligados" : "Desligados"} />
      </View>
      {estado === "ativo" && <T v="sub" style={{ fontSize: 14 }}>Bico novo no seu raio, pagamento garantido e dinheiro liberado.</T>}
      {estado === "pendente" && (
        <>
          <T v="sub" style={{ fontSize: 14 }}>Ligue para saber na hora quando aparecer bico no seu raio.</T>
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
