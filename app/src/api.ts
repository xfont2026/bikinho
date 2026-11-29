import { criarCliente, dados, type RespostaToken } from "@bikinho/api-client";
import { Platform } from "react-native";
import * as SecureStore from "expo-secure-store";

/**
 * Endereço da API. Em aparelho físico use o IP da sua máquina na rede, por exemplo
 * EXPO_PUBLIC_API_URL=http://192.168.0.10:8081. No emulador Android, localhost é 10.0.2.2.
 */
export const BASE =
  process.env.EXPO_PUBLIC_API_URL ?? (Platform.OS === "android" ? "http://10.0.2.2:8081" : "http://localhost:8081");

const CHAVE = "bikinho.refresh";

/** Refresh token no SecureStore (Keychain/Keystore). Na web, só para desenvolvimento, fica no localStorage. */
const cofre = {
  ler: () => (Platform.OS === "web" ? Promise.resolve(localStorage.getItem(CHAVE)) : SecureStore.getItemAsync(CHAVE)),
  gravar: (v: string) => (Platform.OS === "web" ? Promise.resolve(localStorage.setItem(CHAVE, v)) : SecureStore.setItemAsync(CHAVE, v)),
  apagar: () => (Platform.OS === "web" ? Promise.resolve(localStorage.removeItem(CHAVE)) : SecureStore.deleteItemAsync(CHAVE)),
};

let token: string | null = null;
let ouvintes: Array<(t: string | null) => void> = [];
let renovando: Promise<string | null> | null = null;

function definirToken(t: string | null) {
  token = t;
  ouvintes.forEach((f) => f(t));
}

export function aoMudarToken(f: (t: string | null) => void) {
  ouvintes.push(f);
  return () => { ouvintes = ouvintes.filter((x) => x !== f); };
}

/** Guarda a sessão recebida de /auth/token ou /auth/refresh. */
export async function guardarSessao(r: RespostaToken) {
  if (r.refreshToken) await cofre.gravar(r.refreshToken);
  definirToken(r.accessToken ?? null);
}

export async function encerrarSessao() {
  const rt = await cofre.ler();
  if (rt) await api.POST("/api/v1/auth/logout", { body: { refreshToken: rt } }).catch(() => undefined);
  await cofre.apagar();
  definirToken(null);
}

/**
 * Renova a sessão com o refresh token guardado. Uma chamada por vez: o token é rotativo e dois pedidos
 * com o mesmo token fariam a API derrubar a sessão por reuso.
 */
export function renovarSessao(): Promise<string | null> {
  renovando ??= (async () => {
    const rt = await cofre.ler();
    if (!rt) return null;
    const r = await fetch(`${BASE}/api/v1/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: rt }),
    });
    if (!r.ok) {
      if (r.status === 401 || r.status === 400) await cofre.apagar();
      return null;
    }
    const corpo = (await r.json()) as RespostaToken;
    await guardarSessao(corpo);
    return corpo.accessToken ?? null;
  })()
    .catch(() => null)
    .then((t) => { if (!t) definirToken(null); return t; })
    .finally(() => { renovando = null; });
  return renovando;
}

export const api = criarCliente({ baseUrl: BASE, token: () => token, renovar: renovarSessao });

export { dados };
