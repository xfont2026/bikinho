import { useState } from "react";
import { StatusBar } from "expo-status-bar";
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { api, dados } from "@/api";
import { Passarinho } from "@/componentes/icones";
import { Aviso, Botao, Campo, T } from "@/componentes/ui";
import { useSessao } from "@/sessao";
import { cor, fonte, raio } from "@/tema";

/** Login por código no celular, sem senha. Fundo escuro com "Faz um Bikinho." e o formulário num cartão creme, como no portal. */
export default function Entrar() {
  const { entrar } = useSessao();
  const ins = useSafeAreaInsets();
  const [etapa, setEtapa] = useState<"telefone" | "codigo">("telefone");
  const [telefone, setTelefone] = useState("");
  const [codigo, setCodigo] = useState("");
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  const [codigoDev, setCodigoDev] = useState<string | null>(null);

  async function pedirCodigo() {
    setErro(null);
    setEnviando(true);
    try {
      const r = await dados(api.POST("/api/v1/auth/otp", { body: { telefone } }));
      // só vem quando a API roda em modo de desenvolvimento (BIKINHO_OTP_MOSTRAR_CODIGO)
      setCodigoDev(r?.codigoDev ?? null);
      setCodigo(r?.codigoDev ?? "");
      setEtapa("codigo");
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  async function confirmar() {
    setErro(null);
    setEnviando(true);
    try {
      await entrar(telefone, codigo); // o layout raiz troca de tela quando a sessão muda
    } catch (x) {
      setErro(x);
      setEnviando(false);
    }
  }

  return (
    <KeyboardAvoidingView style={{ flex: 1, backgroundColor: cor.fundoEscuro }} behavior={Platform.OS === "ios" ? "padding" : undefined}>
      <StatusBar style="light" />
      <ScrollView style={{ flex: 1 }} keyboardShouldPersistTaps="handled"
        contentContainerStyle={{ padding: 20, paddingTop: ins.top + 20, paddingBottom: 40, gap: 16 }}>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
          <Passarinho tamanho={32} escuro />
          <T style={{ fontFamily: fonte.marca, fontSize: 24, letterSpacing: -1, color: cor.textoClaro }}>
            bikinho<T style={{ fontFamily: fonte.marca, fontSize: 24, color: cor.lima }}>.</T>
          </T>
        </View>

        <View style={{ marginTop: 28, marginBottom: 8, gap: 12 }}>
          <T style={{ fontFamily: fonte.forte, fontSize: 12, letterSpacing: 1.6, color: cor.lima }}>A PLATAFORMA DE SERVIÇOS DO SEU BAIRRO</T>
          <T style={{ fontFamily: fonte.titulo, fontSize: 60, lineHeight: 58, letterSpacing: -3, color: cor.textoClaro }}>
            Faz um{"\n"}<T style={{ fontFamily: fonte.titulo, fontSize: 60, lineHeight: 58, color: cor.lima }}>Bikinho</T>
            <T style={{ fontFamily: fonte.titulo, fontSize: 60, lineHeight: 58, color: cor.coral }}>.</T>
          </T>
          <T style={{ fontFamily: fonte.botao, fontSize: 17, color: cor.textoClaro }}>De bico em bico, o bolso enche.</T>
          <T style={{ color: "rgba(248,247,241,0.7)" }}>Pequenos serviços no seu bairro. Quem precisa publica, quem mora perto faz, e o pagamento é por Pix, dentro do app.</T>
        </View>

        <View style={{ backgroundColor: cor.papel, borderRadius: raio.cartao + 8, padding: 20, gap: 14 }}>
          <View style={{ gap: 2 }}>
            <T style={{ fontFamily: fonte.forte, fontSize: 11, letterSpacing: 1.6, color: cor.destaque }}>ENTRE NO MOVIMENTO</T>
            <T v="h2">Seu próximo bico começa aqui.</T>
          </View>
        {etapa === "telefone" ? (
          <View style={{ gap: 14 }}>
            <Aviso erro={erro} />
            <Campo rotulo="Celular com DDD" placeholder="(11) 98888-1020" keyboardType="phone-pad" autoComplete="tel"
              textContentType="telephoneNumber" value={telefone} onChangeText={setTelefone} onSubmitEditing={pedirCodigo} returnKeyType="send" />
            <Botao titulo="Receber código" carregando={enviando} disabled={telefone.replace(/\D/g, "").length < 10} onPress={pedirCodigo} />
            <T v="pequeno">Mandamos um código por mensagem. Sem senha para lembrar.</T>
          </View>
        ) : (
          <View style={{ gap: 14 }}>
            <T v="sub">Enviamos 6 números para {telefone}. Vale por 5 minutos.</T>
            {codigoDev && <Aviso tipo="info">Modo de desenvolvimento: o código é {codigoDev} e já está preenchido.</Aviso>}
            <Aviso erro={erro} />
            <Campo rotulo="Código" keyboardType="number-pad" autoComplete="one-time-code" textContentType="oneTimeCode" maxLength={6} autoFocus
              value={codigo} onChangeText={(t) => setCodigo(t.replace(/\D/g, ""))} onSubmitEditing={confirmar}
              style={{ fontSize: 24, letterSpacing: 10, textAlign: "center", fontFamily: fonte.forte }} />
            <Botao titulo="Entrar" carregando={enviando} disabled={codigo.length !== 6} onPress={confirmar} />
            <View style={{ flexDirection: "row", justifyContent: "space-between" }}>
              <Link onPress={() => { setEtapa("telefone"); setCodigo(""); }}>Trocar número</Link>
              <Link onPress={pedirCodigo}>Reenviar código</Link>
            </View>
          </View>
        )}
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

function Link({ children, onPress }: { children: string; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} hitSlop={10} accessibilityRole="button" style={{ paddingVertical: 8 }}>
      <T style={{ fontFamily: fonte.forte, fontSize: 14, textDecorationLine: "underline" }}>{children}</T>
    </Pressable>
  );
}
