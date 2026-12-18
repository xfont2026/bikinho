import type { ColorValue } from "react-native";
import Svg, { Circle, Path } from "react-native-svg";
import { cor } from "../tema";

/** Passarinho do bikinho: silhueta em tinta, só o bico em laranja (mesmo desenho do portal). */
export function Passarinho({ tamanho = 28 }: { tamanho?: number }) {
  return (
    <Svg viewBox="0 0 64 52" width={tamanho} height={tamanho * 0.8125}>
      <Path d="M8 30C8 16 18 8 30 8c9 0 15 5 17 12l-6 6c0 11-9 18-21 18H6c3-3 2-8 2-14z" fill={cor.tinta} />
      <Path d="M47 20l14 4-14 6z" fill={cor.destaque} />
      <Circle cx="36" cy="19" r="2.6" fill="#fff" />
      <Path d="M20 44v6M28 44v6" stroke={cor.tinta} strokeWidth={3} strokeLinecap="round" />
    </Svg>
  );
}

const TRACOS = {
  perto: "M12 21s-7-6.2-7-11a7 7 0 0 1 14 0c0 4.8-7 11-7 11zM12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z",
  trabalhos: "M4 8h16v11H4zM9 8V5h6v3M4 13h16",
  perfil: "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c0-4 3.6-6 8-6s8 2 8 6",
  publicar: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 8v8M8 12h8",
} as const;

export function IconeAba({ nome, color }: { nome: keyof typeof TRACOS; color: ColorValue }) {
  return (
    <Svg viewBox="0 0 24 24" width={24} height={24} fill="none" stroke={color} strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round">
      <Path d={TRACOS[nome]} />
    </Svg>
  );
}
