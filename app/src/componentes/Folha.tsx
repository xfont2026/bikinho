import type { ReactNode } from "react";
import { KeyboardAvoidingView, Modal, Platform, Pressable, ScrollView, StyleSheet, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { cor, raio } from "../tema";
import { T } from "./ui";

/** Folha que sobe de baixo (o "dialog" do portal no celular). Tocar fora ou voltar fecha. */
export function Folha({ aberta, onFechar, titulo, sub, children }: {
  aberta: boolean;
  onFechar: () => void;
  titulo: string;
  sub?: string;
  children: ReactNode;
}) {
  const ins = useSafeAreaInsets();
  return (
    <Modal visible={aberta} transparent animationType="slide" onRequestClose={onFechar}>
      <KeyboardAvoidingView behavior={Platform.OS === "ios" ? "padding" : undefined} style={{ flex: 1, justifyContent: "flex-end" }}>
        <Pressable accessibilityLabel="Fechar" onPress={onFechar} style={[StyleSheet.absoluteFill, { backgroundColor: "rgba(20,16,30,0.55)" }]} />
        <View style={{ backgroundColor: cor.superficie, borderTopLeftRadius: raio.cartao + 4, borderTopRightRadius: raio.cartao + 4, maxHeight: "92%" }}>
          <View style={{ alignSelf: "center", width: 40, height: 4, borderRadius: 2, backgroundColor: cor.linha, marginTop: 10 }} />
          <ScrollView contentContainerStyle={{ padding: 20, paddingBottom: ins.bottom + 20, gap: 14 }} keyboardShouldPersistTaps="handled">
            <View style={{ gap: 4 }}>
              <T v="h2">{titulo}</T>
              {sub ? <T v="sub" style={{ fontSize: 14 }}>{sub}</T> : null}
            </View>
            {children}
          </ScrollView>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}
