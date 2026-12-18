import type { ColorValue } from "react-native";
import Svg, { Circle, Path } from "react-native-svg";
import { cor } from "../tema";

/**
 * Passarinho do bikinho (mesmo desenho do portal). No fundo claro: corpo azul e asa limão.
 * No fundo escuro (escuro): corpo limão e asa azul. O bico é sempre coral.
 */
export function Passarinho({ tamanho = 28, escuro = false }: { tamanho?: number; escuro?: boolean }) {
  const corpo = escuro ? cor.lima : cor.destaque;
  return (
    <Svg viewBox="0 0 52 48" width={tamanho} height={tamanho * (48 / 52)}>
      <Path d="M14.2 22.2 5.4 17.8c-.5 7.4 2.3 12.5 8.5 15.1" fill={corpo} />
      <Path d="M12.8 29.4c0-10.1 6.9-17.6 16.2-17.6 5.6 0 9.6 2.3 12 6.5l6.2 2.8-5.9 3.2c-1.8 8-7.5 12.9-16.2 12.9-7.8 0-12.3-2.9-12.3-7.8Z" fill={corpo} />
      <Path d="M20.1 28.1c2.7-5 7.3-6.4 12.4-4.3-1.3 6-5.3 8.5-11.9 7.5" fill={escuro ? cor.destaque : cor.lima} />
      <Path d="m40.4 18.7 7 2.4-6.5 3.3" fill={cor.coral} />
      <Circle cx="34.8" cy="18.1" r="1.65" fill={escuro ? cor.fundoEscuro : cor.papel} />
      <Path d="M22.2 36.2v4.1m7-4.1v4.1" stroke={corpo} strokeWidth={2.2} strokeLinecap="round" />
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
