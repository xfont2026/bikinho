import { ErroApi } from "@bikinho/api-client";
import type { ReactNode } from "react";
import {
  ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View,
  type PressableProps, type StyleProp, type TextInputProps, type TextProps, type ViewStyle,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { cor, fonte, raio } from "../tema";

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
type TipoBotao = "acao" | "tinta" | "contorno" | "perigo";
export function Botao({ titulo, tipo = "acao", carregando, pequeno, style, disabled, ...p }:
  PressableProps & { titulo: string; tipo?: TipoBotao; carregando?: boolean; pequeno?: boolean; style?: StyleProp<ViewStyle> }) {
  const fundo = { acao: cor.destaque, tinta: cor.tinta, contorno: cor.superficie, perigo: "transparent" }[tipo];
  const texto = tipo === "contorno" ? cor.tinta : tipo === "perigo" ? cor.perigo : "#fff";
  const off = disabled || carregando;
  return (
    <Pressable accessibilityRole="button" disabled={off} {...p}
      style={({ pressed }) => [
        s.botao, pequeno && s.botaoPequeno, { backgroundColor: fundo },
        tipo === "contorno" && { borderColor: cor.linhaForte, borderWidth: 1 },
        pressed && { opacity: 0.85 }, off && { opacity: 0.45 }, style,
      ]}>
      {carregando ? <ActivityIndicator color={texto} /> : <Text style={[s.botaoTexto, pequeno && { fontSize: 14 }, { color: texto }]}>{titulo}</Text>}
    </Pressable>
  );
}

export function Chip({ titulo, ativo, onPress, disabled }: { titulo: string; ativo?: boolean; onPress: () => void; disabled?: boolean }) {
  return (
    <Pressable accessibilityRole="button" accessibilityState={{ selected: ativo }} onPress={onPress} disabled={disabled}
      style={[s.chip, ativo && { backgroundColor: cor.tinta, borderColor: cor.tinta }]}>
      <Text style={[s.chipTexto, ativo && { color: "#fff" }]}>{titulo}</Text>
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
    <View style={[s.aviso, { backgroundColor: info ? cor.azulFundo : cor.perigoFundo, borderLeftColor: info ? cor.azul : cor.perigo }]}>
      <T style={{ color: info ? cor.azul : cor.perigo, fontSize: 14 }}>{children ?? mensagemDeErro(erro)}</T>
    </View>
  );
}

/** Ponto colorido + texto, o mesmo padrão de status das listas. */
export function Ponto({ cor: c, texto }: { cor: string; texto: string }) {
  return (
    <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
      <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: c }} />
      <T style={{ fontFamily: fonte.forte, fontSize: 13, color: c }}>{texto}</T>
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
  titulo: { fontFamily: fonte.titulo, fontSize: 28, lineHeight: 32, letterSpacing: -0.5, color: cor.tinta },
  h2: { fontFamily: fonte.titulo, fontSize: 19, lineHeight: 24, color: cor.tinta },
  h3: { fontFamily: fonte.forte, fontSize: 16, lineHeight: 21, color: cor.tinta },
  corpo: { fontFamily: fonte.texto, fontSize: 16, lineHeight: 23, color: cor.tinta },
  sub: { fontFamily: fonte.texto, fontSize: 15, lineHeight: 21, color: cor.suave },
  pequeno: { fontFamily: fonte.texto, fontSize: 13, lineHeight: 18, color: cor.suave },
  rotulo: { fontFamily: fonte.forte, fontSize: 14, color: cor.tinta },
  valor: { fontFamily: fonte.titulo, fontSize: 22, lineHeight: 26, color: cor.tinta },
  cartao: { backgroundColor: cor.superficie, borderColor: cor.linha, borderWidth: 1, borderRadius: raio.cartao, padding: 18 },
  botao: { minHeight: 48, borderRadius: raio.controle, paddingHorizontal: 18, alignItems: "center", justifyContent: "center" },
  botaoPequeno: { minHeight: 40, paddingHorizontal: 14 },
  botaoTexto: { fontFamily: fonte.forte, fontSize: 16 },
  chip: { minHeight: 38, paddingHorizontal: 12, borderRadius: 6, borderWidth: 1, borderColor: cor.linhaForte, backgroundColor: cor.superficie, justifyContent: "center" },
  chipTexto: { fontFamily: fonte.medio, fontSize: 14, color: cor.tinta2 },
  input: {
    minHeight: 48, borderWidth: 1, borderColor: cor.linhaForte, borderRadius: raio.controle, paddingHorizontal: 12,
    backgroundColor: cor.superficie, fontFamily: fonte.texto, fontSize: 16, color: cor.tinta,
  },
  aviso: { borderRadius: raio.controle, padding: 12, borderLeftWidth: 3 },
});
