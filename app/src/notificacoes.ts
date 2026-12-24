import { useQuery, useQueryClient } from "@tanstack/react-query";
import Constants from "expo-constants";
import * as Device from "expo-device";
import * as Notifications from "expo-notifications";
import { useRouter } from "expo-router";
import { useEffect } from "react";
import { Platform } from "react-native";
import { api } from "./api";
import { cor } from "./tema";

/**
 * Push do prestador (bico novo no raio, pagamento garantido, dinheiro liberado, cancelamentos) e do contratante
 * (alguém aceitou, serviço concluído, desistência, contestação decidida).
 * Quem envia é a API (serviço de push do Expo); aqui o app pede permissão, registra o token e abre a tela certa no toque.
 *
 * Só funciona em aparelho de verdade, com build de desenvolvimento ou de loja (o Expo Go no Android não recebe push)
 * e com o projeto ligado ao EAS (`eas init` grava o projectId no app.json).
 */

/** ativo: avisos ligados · pendente: ainda não perguntamos · negado: recusou no sistema · indisponivel: web, simulador ou sem EAS */
export type EstadoPush = "ativo" | "pendente" | "negado" | "indisponivel";

const suportado = Platform.OS !== "web" && Device.isDevice;
const projectId: string | undefined = Constants.expoConfig?.extra?.eas?.projectId ?? Constants.easConfig?.projectId;
let tokenRegistrado: string | null = null;
/** Último token do aparelho visto pelo listener: o iOS avisa de novo a cada leitura do token, mesmo sem troca. */
let tokenAparelho: string | null = null;

if (suportado) {
  Notifications.setNotificationHandler({
    handleNotification: async () => ({ shouldShowBanner: true, shouldShowList: true, shouldPlaySound: true, shouldSetBadge: false }),
  });
}

async function prepararCanal() {
  if (Platform.OS !== "android") return;
  // precisa existir antes de pedir permissão no Android 13+; o id "bicos" é o channelId que a API envia
  await Notifications.setNotificationChannelAsync("bicos", {
    name: "Bicos e pagamentos",
    importance: Notifications.AndroidImportance.HIGH,
    lightColor: cor.destaque,
  });
}

async function registrarToken() {
  if (!projectId) {
    if (__DEV__) console.warn("[push] Sem projectId do EAS: rode `npx eas init` no app/ para receber push.");
    return false;
  }
  const { data } = await Notifications.getExpoPushTokenAsync({ projectId });
  if (data !== tokenRegistrado) {
    await api.POST("/api/v1/me/dispositivos", { body: { token: data, plataforma: Platform.OS as "ios" | "android" } });
    tokenRegistrado = data;
  }
  return true;
}

/** Lê o estado sem incomodar; se a permissão já existe, garante que o token está registrado na API. */
async function estadoAtual(): Promise<EstadoPush> {
  if (!suportado || !projectId) return "indisponivel";
  const p = await Notifications.getPermissionsAsync();
  if (p.granted) {
    await prepararCanal();
    return (await registrarToken()) ? "ativo" : "indisponivel";
  }
  return p.canAskAgain ? "pendente" : "negado";
}

/** Pede a permissão (só quando o prestador toca em "Ativar avisos") e registra o aparelho. */
export async function ativarPush(): Promise<EstadoPush> {
  if (!suportado || !projectId) return "indisponivel";
  await prepararCanal();
  const p = await Notifications.requestPermissionsAsync();
  if (!p.granted) return p.canAskAgain ? "pendente" : "negado";
  return (await registrarToken()) ? "ativo" : "indisponivel";
}

/** Ao sair da conta: o aparelho para de receber avisos dessa pessoa. */
export async function esquecerAparelho() {
  if (!tokenRegistrado) return;
  const token = tokenRegistrado;
  tokenRegistrado = null;
  await api.POST("/api/v1/me/dispositivos/remover", { body: { token } }).catch(() => undefined);
}

export function useEstadoPush() {
  return useQuery({ queryKey: ["push"], queryFn: estadoAtual, staleTime: Infinity, retry: false });
}

/** Fica montado nas abas: abre a tela do aviso tocado, atualiza as listas quando chega um aviso e acompanha troca de token. */
export const useAvisosPush: () => void = suportado ? useAvisosNoAparelho : () => {};

function useAvisosNoAparelho() {
  const router = useRouter();
  const qc = useQueryClient();
  const ultimo = Notifications.useLastNotificationResponse();

  useEffect(() => {
    const recebido = Notifications.addNotificationReceivedListener(() => qc.invalidateQueries({ queryKey: ["bicos"] }));
    // Só reage a troca de verdade. getExpoPushTokenAsync lê o token do aparelho e isso dispara este listener de novo;
    // sem comparar, cada registro pedia outro registro e o app entrava em laço (milhares de POST /me/dispositivos).
    const novoToken = Notifications.addPushTokenListener((t) => {
      const valor = typeof t.data === "string" ? t.data : JSON.stringify(t.data);
      if (valor === tokenAparelho) return;
      const primeiro = tokenAparelho === null;
      tokenAparelho = valor;
      if (primeiro) return; // primeira leitura desta sessão: é o token que acabou de ser registrado
      tokenRegistrado = null;
      qc.invalidateQueries({ queryKey: ["push"] });
    });
    return () => { recebido.remove(); novoToken.remove(); };
  }, [qc]);

  // cobre o toque com o app aberto, em segundo plano e o app abrindo a partir do aviso
  useEffect(() => {
    if (!ultimo || ultimo.actionIdentifier !== Notifications.DEFAULT_ACTION_IDENTIFIER) return;
    const tela = ultimo.notification.request.content.data?.tela;
    qc.invalidateQueries({ queryKey: ["bicos"] });
    router.navigate(tela === "trabalhos" ? "/trabalhos" : tela === "meus-bicos" ? "/bicos" : "/");
    Notifications.clearLastNotificationResponseAsync();
  }, [ultimo, router, qc]);
}
