/**
 * Mesmos tokens do portal (portal/src/estilos.css), tema claro: base neutra, tangerina só de acento (botão principal,
 * aba ativa, ícones, bico do passarinho) sempre com texto em tinta escura, azul para ações de andamento.
 * Archivo nos títulos e Inter no texto. Bicos são tickets com picote.
 */
export const cor = {
  papel: "#faf8f5",
  superficie: "#ffffff",
  tinta: "#1d1b2e",
  tinta2: "#45405a",
  suave: "#6b6577",
  linha: "#ece7e0",
  linhaForte: "#ddd6cc",
  /** tangerina: fundo de botão principal e selos, sempre com texto em tinta */
  destaque: "#ff6a2b",
  /** tangerina escura: texto e ícones laranja */
  destaqueEscuro: "#d94e13",
  /** pêssego suave: realce de fundo (aba ativa, número importante, contato) */
  suaveLaranja: "#fff1e8",
  verde: "#127a4a",
  verdeFundo: "#dcf5e8",
  ambar: "#7a5a00",
  ambarFundo: "#fff2c2",
  azul: "#2f6bff",
  azulFundo: "#e3ebff",
  perigo: "#b42318",
  perigoFundo: "#fdecea",
} as const;

export const fonte = {
  titulo: "Archivo_800ExtraBold",
  marca: "Archivo_800ExtraBold",
  tituloLeve: "Archivo_700Bold",
  texto: "Inter_400Regular",
  medio: "Inter_500Medium",
  forte: "Inter_600SemiBold",
} as const;

export const raio = { cartao: 16, controle: 12 } as const;

/** A sombra suave dos cartões do portal (0 1px 2px + 0 4px 16px, quase transparente). */
export const sombra = {
  shadowColor: "#1d1b2e",
  shadowOpacity: 0.06,
  shadowRadius: 12,
  shadowOffset: { width: 0, height: 4 },
  elevation: 2,
} as const;
