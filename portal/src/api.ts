import { criarCliente, dados, type RespostaToken } from "@bikinho/api-client";

const BASE = import.meta.env.VITE_API_URL ?? "";

let token: string | null = null;
let ouvintes: Array<(t: string | null) => void> = [];
let renovando: Promise<string | null> | null = null;

export function definirToken(t: string | null) {
  token = t;
  ouvintes.forEach((f) => f(t));
}

export function aoMudarToken(f: (t: string | null) => void) {
  ouvintes.push(f);
  return () => { ouvintes = ouvintes.filter((x) => x !== f); };
}

/**
 * Renova a sessão pelo cookie HttpOnly. Uma única chamada por vez: o refresh token é rotativo e
 * dois pedidos com o mesmo token fariam a API derrubar a sessão por reuso.
 */
export function renovarSessao(): Promise<string | null> {
  renovando ??= fetch(`${BASE}/api/v1/auth/refresh`, { method: "POST", credentials: "include" })
    .then(async (r) => (r.ok ? ((await r.json()) as RespostaToken).accessToken ?? null : null))
    .catch(() => null)
    .then((t) => { definirToken(t); return t; })
    .finally(() => { renovando = null; });
  return renovando;
}

export const api = criarCliente({
  baseUrl: BASE,
  token: () => token,
  renovar: renovarSessao,
  credentials: "include",
});

export { dados };

/** Endereço de uma foto (perfil ou portfólio). Abre sem login: o id é aleatório e só fotos públicas saem por ele. */
export function urlArquivo(id?: string | null) {
  return id ? `${BASE}/api/v1/arquivos/${id}` : undefined;
}
