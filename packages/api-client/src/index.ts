import createClient, { type Middleware } from "openapi-fetch";
import type { components, paths } from "./schema";

export type { components, paths };
type S = components["schemas"];

export type Me = S["MeDto"];
export type TipoUsuario = NonNullable<Me["tipo"]>;
export type Bico = S["BicoDto"];
export type StatusBico = NonNullable<Bico["status"]>;
export type Categoria = S["CategoriaDto"];
export type CategoriaAdmin = S["CategoriaAdminDto"];
export type ProfissaoAdmin = S["ProfissaoAdminDto"];
export type GrupoProfissoes = S["Grupo"];
export type ProfissaoCatalogo = S["ProfissaoCatalogo"];
export type Estimativa = S["Estimativa"];
export type PerfilPrestador = S["PerfilPrestadorDto"];
export type PerfilProfissional = S["PerfilProfissional"];
export type PerfilPublico = S["PerfilPublico"];
export type ArquivoInfo = S["ArquivoInfo"];
export type Area = S["AreaDto"];
export type PrestadorNoRaio = S["PrestadorNoRaio"];
export type Pagamento = S["PagamentoDto"];
export type Painel = S["Painel"];
export type Taxa = S["TaxaDto"];
export type UsuarioAdmin = S["UsuarioAdminDto"];
export type RespostaToken = S["RespostaToken"];

/** Erro no formato Problem Details (RFC 9457) devolvido pela API. */
export interface Problema {
  status?: number;
  title?: string;
  detail?: string;
  codigo?: string;
}

export class ErroApi extends Error {
  constructor(public readonly status: number, public readonly problema: Problema) {
    super(problema.detail ?? problema.title ?? `Erro ${status}`);
  }
}

export interface OpcoesCliente {
  baseUrl: string;
  /** Token de acesso atual (ou nulo). */
  token: () => string | null;
  /** Chamado num 401: deve renovar a sessão e devolver o novo token, ou nulo para desistir. */
  renovar?: () => Promise<string | null>;
  credentials?: RequestCredentials;
}

/** Cliente tipado pelo contrato OpenAPI, usado pelo portal e pelo app. */
export function criarCliente(o: OpcoesCliente) {
  // Num 401, renova a sessão uma vez e repete a requisição com o novo token.
  const comRenovacao = async (req: Request): Promise<Response> => {
    const copia = req.clone();
    const r = await fetch(req);
    if (r.status !== 401 || !o.renovar || req.url.includes("/auth/")) return r;
    const novo = await o.renovar();
    if (!novo) return r;
    copia.headers.set("Authorization", `Bearer ${novo}`);
    return fetch(copia);
  };
  const cliente = createClient<paths>({ baseUrl: o.baseUrl, credentials: o.credentials, fetch: comRenovacao });
  const auth: Middleware = {
    onRequest({ request }) {
      const t = o.token();
      if (t) request.headers.set("Authorization", `Bearer ${t}`);
      return request;
    },
  };
  cliente.use(auth);
  return cliente;
}

export type Cliente = ReturnType<typeof criarCliente>;

/** Converte o resultado do openapi-fetch em dado ou exceção ErroApi. */
export async function dados<T>(p: Promise<{ data?: T; error?: unknown; response: Response }>): Promise<T> {
  const { data, error, response } = await p;
  if (!response.ok) throw new ErroApi(response.status, (error ?? {}) as Problema);
  return data as T;
}

export function reais(centavos: number | undefined | null): string {
  return ((centavos ?? 0) / 100).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}
