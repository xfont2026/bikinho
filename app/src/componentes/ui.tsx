import { ErroApi } from "@bikinho/api-client";
import type { ReactNode } from "react";
import {
  ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View,
  type PressableProps, type StyleProp, type TextInputProps, type TextProps, type ViewStyle,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { cor, fonte, raio, sombra } from "../tema";

/* ---------- texto ---------- */
type Variante = "titulo" | "h2" | "h3" | "corpo" | "sub" | "pequeno" | "rotulo" | "valor";
export function T({ v = "corpo", style, ...p }: TextProps & { v?: Variante }) {
  return <Text {...p} style={[s[v], style]} />;
}

/* ---------- tela ---------- */
/** Tela rolável com o fundo papel e respiro para a barra de status. */
export function Tela({ children, titulo, sub, semTopo }: { children: ReactNode; titulo?: string; sub?: string; semTopo?: boolean }) {
  const ins = useSafeAreaInsets();
  return (
    <ScrollView style={{ flex: 1, backgroundColor: cor.papel }}
      contentContainerStyle={{ padding: 20, paddingTop: (semTopo ? 0 : ins.top) + 20, paddingBottom: 40, gap: 16 }}
      keyboardShouldPersistTaps="handled">
      {titulo && (
        <View style={{ gap: 4, marginBottom: 4 }}>
          <T v="titulo">{titulo}</T>
          {sub && <T v="sub">{sub}</T>}
        </View>
      )}
      {children}
    </ScrollView>
  );
}

export function Cartao({ children, style }: { children: ReactNode; style?: StyleProp<ViewStyle> }) {
  return <View style={[s.cartao, style]}>{children}</View>;
}

/* ---------- botões ---------- */
/** acao = azul elétrico (principal), lima = limão (sobre fundo escuro), tinta = escuro, azul = andamento, contorno, perigo = texto vermelho. */
type TipoBotao = "acao" | "lima" | "tinta" | "azul" | "contorno" | "perigo";
export function Botao({ titulo, tipo = "acao", carregando, pequeno, style, disabled, ...p }:
  PressableProps & { titulo: string; tipo?: TipoBotao; carregando?: boolean; pequeno?: boolean; style?: StyleProp<ViewStyle> }) {
  const fundo = { acao: cor.destaque, lima: cor.lima, tinta: cor.tinta, azul: cor.azul, contorno: "transparent", perigo: "transparent" }[tipo];
  // limão sempre com texto em tinta escura (contraste); azul e tinta com texto claro, como no portal
  const texto = tipo === "lima" || tipo === "contorno" ? cor.tinta : tipo === "perigo" ? cor.perigo : "#fff";
  const off = disabled || carregando;
  return (
    <Pressable accessibilityRole="button" disabled={off} {...p}
      style={({ pressed }) => [
        s.botao, pequeno && s.botaoPequeno, { backgroundColor: fundo },
        tipo === "contorno" && { borderColor: cor.linha, borderWidth: 1.5 },
        pressed && { opacity: 0.85 }, off && { opacity: 0.45 }, style,
      ]}>
      {carregando ? <ActivityIndicator color={texto} /> : <Text style={[s.botaoTexto, pequeno && { fontSize: 14 }, { color: texto }]}>{titulo}</Text>}
    </Pressable>
  );
}

export function Chip({ titulo, ativo, onPress, disabled }: { titulo: string; ativo?: boolean; onPress: () => void; disabled?: boolean }) {
  return (
    <Pressable accessibilityRole="button" accessibilityState={{ selected: ativo }} onPress={onPress} disabled={disabled}
      style={[s.chip, ativo && { backgroundColor: cor.suaveLaranja, borderColor: cor.suaveLaranja }, disabled && !ativo && { opacity: 0.45 }]}>
      <Text style={[s.chipTexto, ativo && { color: cor.lilasTexto, fontFamily: fonte.forte }]}>{titulo}</Text>
    </Pressable>
  );
}

/* ---------- formulário ---------- */
export function Campo({ rotulo, dica, erro, ...p }: TextInputProps & { rotulo: string; dica?: string; erro?: string }) {
  return (
    <View style={{ gap: 6 }}>
      <T v="rotulo">{rotulo}</T>
      <TextInput placeholderTextColor={cor.suave} {...p} style={[s.input, erro ? { borderColor: cor.perigo } : null, p.style]} />
      {erro ? <T v="pequeno" style={{ color: cor.perigo }}>{erro}</T> : dica ? <T v="pequeno">{dica}</T> : null}
    </View>
  );
}

/* ---------- avisos ---------- */
export function mensagemDeErro(e: unknown) {
  if (e instanceof ErroApi) return e.message;
  if (e instanceof TypeError) return "Sem conexão com o servidor. Verifique a internet.";
  return e instanceof Error ? e.message : "Algo deu errado. Tente de novo.";
}

export function Aviso({ erro, children, tipo = "erro" }: { erro?: unknown; children?: ReactNode; tipo?: "erro" | "info" }) {
  if (!erro && !children) return null;
  const info = tipo === "info";
  return (
    <View style={[s.aviso, { backgroundColor: info ? cor.azulFundo : cor.perigoFundo }]}>
      <T style={{ color: info ? cor.azul : cor.perigo, fontSize: 14 }}>{children ?? mensagemDeErro(erro)}</T>
    </View>
  );
}

/** Pílula de status com fundo suave, como no portal. */
export function Pilula({ cor: c, fundo, texto }: { cor: string; fundo: string; texto: string }) {
  return (
    <View style={{ alignSelf: "flex-start", backgroundColor: fundo, borderRadius: 99, paddingHorizontal: 9, paddingVertical: 3 }}>
      <Text style={{ fontFamily: fonte.forte, fontSize: 12, color: c }}>{texto}</Text>
    </View>
  );
}

/** Picote do ticket: linha tracejada com dois "furos" da cor do fundo nas pontas. */
export function Picote() {
  return (
    <View style={{ height: 20, justifyContent: "center", marginHorizontal: -1 }}>
      <View style={{ borderTopWidth: 2, borderStyle: "dashed", borderColor: cor.linha, marginHorizontal: 10 }} />
      <View style={[s.furo, { left: -11 }]} />
      <View style={[s.furo, { right: -11 }]} />
    </View>
  );
}

/** Número de destaque (indicador). "destaque" = fundo lilás e número em azul. */
export function Indicador({ rotulo, valor, destaque }: { rotulo: string; valor: string; destaque?: boolean }) {
  return (
    <View style={[s.indicador, destaque ? { backgroundColor: cor.suaveLaranja, borderColor: "transparent", elevation: 0, shadowOpacity: 0 } : null]}>
      <T v="valor" style={[{ fontSize: 20 }, destaque ? { color: cor.destaqueEscuro } : null]} numberOfLines={1} adjustsFontSizeToFit>{valor}</T>
      <T v="pequeno">{rotulo}</T>
    </View>
  );
}

export function Carregando() {
  return <View style={{ padding: 32 }}><ActivityIndicator color={cor.tinta} /></View>;
}

export function Vazio({ children, acao }: { children: ReactNode; acao?: ReactNode }) {
  return (
    <Cartao style={{ paddingVertical: 32, gap: 14 }}>
      <T style={{ color: cor.tinta2 }}>{children}</T>
      {acao}
    </Cartao>
  );
}

const s = StyleSheet.create({
  titulo: { fontFamily: fonte.titulo, fontSize: 28, lineHeight: 32, letterSpacing: -1, color: cor.tinta },
  h2: { fontFamily: fonte.titulo, fontSize: 20, lineHeight: 24, color: cor.tinta },
  h3: { fontFamily: fonte.tituloLeve, fontSize: 17, lineHeight: 22, color: cor.tinta },
  corpo: { fontFamily: fonte.texto, fontSize: 16, lineHeight: 23, color: cor.tinta },
  sub: { fontFamily: fonte.texto, fontSize: 15, lineHeight: 21, color: cor.suave },
  pequeno: { fontFamily: fonte.texto, fontSize: 13, lineHeight: 18, color: cor.suave },
  rotulo: { fontFamily: fonte.forte, fontSize: 14, color: cor.tinta },
  valor: { fontFamily: fonte.titulo, fontSize: 24, lineHeight: 28, color: cor.tinta },
  cartao: { backgroundColor: cor.superficie, borderColor: cor.linha, borderWidth: 1, borderRadius: raio.cartao, padding: 18, ...sombra },
  indicador: { flex: 1, backgroundColor: cor.superficie, borderColor: cor.linha, borderWidth: 1, borderRadius: 14, padding: 14, gap: 2, ...sombra },
  furo: { position: "absolute", width: 20, height: 20, borderRadius: 10, backgroundColor: cor.papel },
  botao: { minHeight: 48, borderRadius: raio.controle, paddingHorizontal: 18, alignItems: "center", justifyContent: "center" },
  botaoPequeno: { minHeight: 40, paddingHorizontal: 14 },
  botaoTexto: { fontFamily: fonte.botao, fontSize: 16 },
  chip: { minHeight: 38, paddingHorizontal: 14, borderRadius: 10, borderWidth: 1, borderColor: cor.linha, backgroundColor: cor.superficie, justifyContent: "center" },
  chipTexto: { fontFamily: fonte.medio, fontSize: 14, color: cor.suave },
  input: {
    minHeight: 48, borderWidth: 1.5, borderColor: cor.linha, borderRadius: raio.controle, paddingHorizontal: 12,
    backgroundColor: cor.superficie, fontFamily: fonte.texto, fontSize: 16, color: cor.tinta,
  },
  aviso: { borderRadius: raio.controle, padding: 12 },
});
