import { useState } from "react";
import { Pressable, View } from "react-native";
import { api, dados } from "@/api";
import { abrirPrivacidade, abrirTermos } from "@/componentes/Privacidade";
import { Aviso, Botao, Campo, T, Tela } from "@/componentes/ui";
import { useSessao } from "@/sessao";
import { cor } from "@/tema";

/** O app é do prestador: o cadastro aqui sempre cria conta de prestador. */
export default function Cadastro() {
  const { atualizarMe, sair } = useSessao();
  const [nome, setNome] = useState("");
  const [email, setEmail] = useState("");
  const [aceite, setAceite] = useState(false);
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  const nomeOk = nome.trim().length >= 2;
  const emailOk = !email || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);

  async function enviar() {
    setErro(null);
    setEnviando(true);
    try {
      await dados(api.POST("/api/v1/me/cadastro", {
        body: { tipo: "PRESTADOR", nome: nome.trim(), email: email.trim() || undefined, consentimento: aceite },
      }));
      await atualizarMe();
    } catch (x) {
      setErro(x);
      setEnviando(false);
    }
  }

  return (
    <Tela titulo="Falta pouco" sub="Seu nome aparece para quem contrata. Depois você diz de onde sai e até onde topa ir.">
      <Aviso erro={erro} />
      <Campo rotulo="Nome completo" autoComplete="name" textContentType="name" value={nome} onChangeText={setNome} />
      <Campo rotulo="E-mail" dica="Opcional, para receber os comprovantes." keyboardType="email-address" autoCapitalize="none"
        autoComplete="email" value={email} onChangeText={setEmail} erro={emailOk ? undefined : "E-mail inválido."} />
      <Pressable accessibilityRole="checkbox" accessibilityState={{ checked: aceite }} onPress={() => setAceite(!aceite)}
        style={{ flexDirection: "row", gap: 12, alignItems: "flex-start", paddingVertical: 4 }}>
        <View style={{
          width: 22, height: 22, borderRadius: 5, borderWidth: 1.5, marginTop: 1, alignItems: "center", justifyContent: "center",
          borderColor: aceite ? cor.tinta : cor.linhaForte, backgroundColor: aceite ? cor.tinta : cor.superficie,
        }}>
          {aceite && <T style={{ color: "#fff", fontSize: 14, lineHeight: 16 }}>✓</T>}
        </View>
        <T style={{ flex: 1, fontSize: 14, color: cor.tinta2 }}>
          Li e aceito os{" "}
          <T style={{ fontSize: 14, textDecorationLine: "underline" }} onPress={abrirTermos}>termos de uso</T> e a{" "}
          <T style={{ fontSize: 14, textDecorationLine: "underline" }} onPress={abrirPrivacidade}>política de privacidade</T>.
          Meu telefone só aparece para o contratante depois que o bico é pago.
        </T>
      </Pressable>
      <Botao titulo="Criar conta de prestador" carregando={enviando} disabled={!nomeOk || !emailOk || !aceite} onPress={enviar} />
      <T v="pequeno">
        Quer contratar um serviço? Use o portal no computador.{" "}
        <T v="pequeno" style={{ textDecorationLine: "underline" }} onPress={() => sair()}>Sair</T>
      </T>
    </Tela>
  );
}

