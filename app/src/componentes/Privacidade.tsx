import { useMutation } from "@tanstack/react-query";
import * as WebBrowser from "expo-web-browser";
import { Alert, Pressable, Share, View } from "react-native";
import { api, dados } from "@/api";
import { useSessao } from "@/sessao";
import { cor, fonte } from "@/tema";
import { Aviso, Botao, Cartao, T } from "./ui";

/** Portal onde ficam os termos e a política (o app abre no navegador). Em produção: EXPO_PUBLIC_PORTAL_URL. */
const PORTAL = process.env.EXPO_PUBLIC_PORTAL_URL ?? "http://localhost:5173";

export const abrirTermos = () => WebBrowser.openBrowserAsync(`${PORTAL}/termos`);
export const abrirPrivacidade = () => WebBrowser.openBrowserAsync(`${PORTAL}/privacidade`);

/** Direitos do titular dentro do app: cópia dos dados e exclusão da conta (LGPD; exigido pela App Store e Play Store). */
export function CartaoPrivacidade() {
  const { sair } = useSessao();
  const exportar = useMutation({
    mutationFn: () => dados(api.GET("/api/v1/me/dados")),
    onSuccess: (d) => Share.share({ title: "Meus dados no bikinho", message: JSON.stringify(d, null, 2) }),
  });
  const excluir = useMutation({
    mutationFn: () => dados(api.DELETE("/api/v1/me")),
    onSuccess: () => sair(),
  });

  function confirmarExclusao() {
    Alert.alert(
      "Excluir sua conta?",
      "É definitivo. Seu nome, telefone, e-mail e área de atendimento são apagados e você sai do app. "
        + "Bicos e pagamentos já feitos ficam guardados sem os seus dados, como a lei exige.",
      [
        { text: "Voltar", style: "cancel" },
        { text: "Excluir conta", style: "destructive", onPress: () => excluir.mutate() },
      ],
    );
  }

  return (
    <Cartao style={{ gap: 12 }}>
      <T v="h2">Privacidade</T>
      <View style={{ flexDirection: "row", gap: 16 }}>
        <Link titulo="Termos de uso" onPress={abrirTermos} />
        <Link titulo="Política de privacidade" onPress={abrirPrivacidade} />
      </View>
      <Aviso erro={exportar.error ?? excluir.error} />
      <Botao titulo="Baixar meus dados" tipo="contorno" carregando={exportar.isPending} onPress={() => exportar.mutate()} />
      <Pressable onPress={confirmarExclusao} disabled={excluir.isPending} accessibilityRole="button" hitSlop={8}
        style={{ alignSelf: "flex-start", paddingVertical: 6 }}>
        <T style={{ fontFamily: fonte.forte, fontSize: 14, color: cor.perigo }}>
          {excluir.isPending ? "Excluindo…" : "Excluir minha conta"}
        </T>
      </Pressable>
    </Cartao>
  );
}

function Link({ titulo, onPress }: { titulo: string; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} accessibilityRole="link" hitSlop={8}>
      <T style={{ fontFamily: fonte.forte, fontSize: 14, textDecorationLine: "underline" }}>{titulo}</T>
    </Pressable>
  );
}
