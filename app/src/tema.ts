/**
 * Mesmos tokens do portal (portal/src/estilos.css), no layout do protótipo BIKINHO_NAVEGAVEL (V4): conteúdo claro,
 * azul #3046e8 como cor da marca (botão principal, aba ativa, ícones), limão #ccf900 como destaque sobre o fundo escuro
 * (sempre com texto em tinta), topo escuro #0e1721. Archivo extra-negrito nos títulos e Manrope no texto.
 */
export const cor = {
  papel: "#f5f6f8",
  superficie: "#ffffff",
  tinta: "#0d1620",
  tinta2: "#172744",
  suave: "#596773",
  linha: "#e2e6ed",
  linhaForte: "#c9d0db",
  /** azul elétrico: fundo do botão principal e selos, sempre com texto claro */
  destaque: "#3046e8",
  /** azul para texto e ícones de destaque (aba ativa, links) */
  destaqueEscuro: "#3046e8",
  /** lilás suave: realce de fundo (aba ativa, chip ligado, número importante) */
  suaveLaranja: "#e9edff",
  /** texto sobre o lilás */
  lilasTexto: "#172744",
  /** limão: destaque sobre o fundo escuro, sempre com texto em tinta */
  lima: "#ccf900",
  /** fundo escuro da marca (entrada, topo) e o texto claro sobre ele */
  fundoEscuro: "#0e1721",
  textoClaro: "#ffffff",
  /** coral: bico do passarinho e etiquetas */
  coral: "#ff6539",
  verde: "#127a4a",
  verdeFundo: "#dcf5e8",
  ambar: "#7a5a00",
  ambarFundo: "#fff2c2",
  azul: "#3046e8",
  azulFundo: "#e9edff",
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
  shadowColor: "#163b27",
  shadowOpacity: 0.07,
  shadowRadius: 12,
  shadowOffset: { width: 0, height: 4 },
  elevation: 2,
} as const;
