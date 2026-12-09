import type { StatusBico } from "@bikinho/api-client";

export { reais } from "@bikinho/api-client";

export const ROTULO_STATUS: Record<StatusBico, string> = {
  ABERTO: "Aberto",
  AGUARDANDO_PAGAMENTO: "Aguardando pagamento",
  ACEITO: "Em andamento",
  CONCLUIDO: "Aguardando confirmação",
  EM_CONTESTACAO: "Em contestação",
  PAGO: "Pago",
  CANCELADO: "Cancelado",
};

export function data(iso?: string) {
  return iso ? new Date(iso + "T12:00").toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }) : "—";
}

export function km(d?: number | null) {
  if (d == null) return "";
  return d < 1 ? "menos de 1 km" : `${d.toFixed(1).replace(".", ",")} km`;
}

export function telefone(t?: string) {
  if (!t) return "";
  const d = t.replace(/^55/, "");
  return d.length === 11 ? `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}` : `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
}

export function hojeMais(dias: number) {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return d.toISOString().slice(0, 10);
}

/** "6 unidade" → "6 unidades"; m², m³ e "h" ficam como estão. */
export function plural(unidade: string, n: number) {
  if (n <= 1 || !/^[a-zà-ú]+$/i.test(unidade)) return unidade;
  return unidade.endsWith("m") ? unidade.slice(0, -1) + "ns" : unidade + "s";
}

export const MOTIVO_CONTESTACAO: Record<string, string> = {
  NAO_COMPARECEU: "O prestador não apareceu",
  SERVICO_INCOMPLETO: "O serviço ficou pela metade",
  SERVICO_MAL_FEITO: "O serviço foi mal feito",
  OUTRO: "Outro motivo",
};

/** "qui., 12 dez., 14:30": prazos com hora. */
export function dataHora(iso?: string) {
  return iso ? new Date(iso).toLocaleString("pt-BR", { weekday: "short", day: "2-digit", month: "short", hour: "2-digit", minute: "2-digit" }) : "—";
}
