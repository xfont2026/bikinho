/**
 * Mesmos tokens do portal (portal/src/estilos.css), identidade "Faz um Bikinho": base creme, azul elétrico como cor
 * da marca (botão principal, aba ativa, ícones), limão como destaque sobre fundo escuro (sempre com texto em tinta),
 * tinta como fundo escuro. Archivo extra-negrito nos títulos e Manrope no texto. Bicos são tickets com picote.
 * Hex calculados a partir dos oklch do portal.
 */
export const cor = {
  papel: "#f7f6f0",
  superficie: "#fefdfb",
  tinta: "#141924",
  tinta2: "#2c3645",
  suave: "#535b69",
  linha: "#e2e0d9",
  linhaForte: "#c9c7c1",
  /** azul elétrico: fundo do botão principal e selos, sempre com texto claro */
  destaque: "#2c47d7",
  /** azul para texto e ícones de destaque (aba ativa, links) */
  destaqueEscuro: "#2c47d7",
  /** lilás suave: realce de fundo (aba ativa, chip ligado, número importante) */
  suaveLaranja: "#e3e9ff",
  /** texto sobre o lilás */
  lilasTexto: "#1f3385",
  /** limão: destaque sobre o fundo escuro, sempre com texto em tinta */
  lima: "#d0f500",
  /** fundo escuro da marca (entrada, topo) e o texto claro sobre ele */
  fundoEscuro: "#171923",
  textoClaro: "#f8f7f1",
  /** coral: bico do passarinho e etiquetas */
  coral: "#ff6f4a",
  verde: "#127a4a",
  verdeFundo: "#dcf5e8",
  ambar: "#7a5a00",
  ambarFundo: "#fff2c2",
  azul: "#2c47d7",
  azulFundo: "#e3e9ff",
  perigo: "#b42318",
  perigoFundo: "#fdecea",
} as const;

export const fonte = {
  titulo: "Archivo_900Black",
  marca: "Archivo_800ExtraBold",
  tituloLeve: "Archivo_800ExtraBold",
  texto: "Manrope_400Regular",
  medio: "Manrope_500Medium",
  forte: "Manrope_700Bold",
  botao: "Manrope_800ExtraBold",
} as const;

export const raio = { cartao: 16, controle: 12 } as const;

/** A sombra suave dos cartões do portal. */
export const sombra = {
  shadowColor: "#141924",
  shadowOpacity: 0.07,
  shadowRadius: 12,
  shadowOffset: { width: 0, height: 4 },
  elevation: 2,
} as const;
