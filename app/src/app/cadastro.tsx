import { useState } from "react";
import { Pressable, View } from "react-native";
import { api, dados } from "@/api";
import { abrirPrivacidade, abrirTermos } from "@/componentes/Privacidade";
import { Aviso, Botao, Campo, T, Tela } from "@/componentes/ui";
import { useSessao } from "@/sessao";
import { cor, fonte } from "@/tema";

type Tipo = "PRESTADOR" | "FORNECEDOR";

const OPCOES: { tipo: Tipo; titulo: string; texto: string }[] = [
  { tipo: "PRESTADOR", titulo: "Quero fazer bicos", texto: "Veja serviços perto de você, aceite e receba pelo Pix." },
  { tipo: "FORNECEDOR", titulo: "Quero contratar", texto: "Publique um serviço e alguém do bairro faz." },
];

/** Cada conta tem um papel: quem faz bicos (prestador) ou quem contrata (contratante, "FORNECEDOR" na API). */
export default function Cadastro() {
  const { atualizarMe, sair } = useSessao();
  const [tipo, setTipo] = useState<Tipo | null>(null);
  const [nome, setNome] = useState("");
  const [email, setEmail] = useState("");
  const [aceite, setAceite] = useState(false);
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  const nomeOk = nome.trim().length >= 2;
  const emailValido = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
  // o contratante paga com Pix, e o Pix pede e-mail
  const emailOk = tipo === "FORNECEDOR" ? emailValido : !email || emailValido;

  async function enviar() {
    setErro(null);
    setEnviando(true);
    try {
      await dados(api.POST("/api/v1/me/cadastro", {
        body: { tipo: tipo!, nome: nome.trim(), email: email.trim() || undefined, consentimento: aceite },
      }));
      await atualizarMe();
    } catch (x) {
      setErro(x);
      setEnviando(false);
    }
  }

  return (
    <Tela titulo="Falta pouco" sub="Como você vai usar o bikinho? Cada conta é de um tipo.">
      <Aviso erro={erro} />
      <View style={{ gap: 8 }} accessibilityRole="radiogroup">
        {OPCOES.map((o) => {
          const on = tipo === o.tipo;
          return (
            <Pressable key={o.tipo} onPress={() => setTipo(o.tipo)} accessibilityRole="radio" accessibilityState={{ checked: on }}
              style={{ padding: 16, borderRadius: 14, borderWidth: 1.5, gap: 2,
                borderColor: on ? cor.destaque : cor.linha, backgroundColor: on ? cor.suaveLaranja : cor.superficie }}>
              <T style={{ fontFamily: fonte.tituloLeve, fontSize: 17, color: on ? cor.destaqueEscuro : cor.tinta }}>{o.titulo}</T>
              <T v="pequeno" style={{ fontSize: 14 }}>{o.texto}</T>
            </Pressable>
          );
        })}
      </View>
      {tipo && (
        <>
          <Campo rotulo={tipo === "FORNECEDOR" ? "Nome ou empresa" : "Nome completo"} autoComplete="name" textContentType="name"
            value={nome} onChangeText={setNome}
            dica={tipo === "PRESTADOR" ? "Aparece para quem contrata." : "Aparece para quem aceitar seu bico."} />
          <Campo rotulo="E-mail" keyboardType="email-address" autoCapitalize="none" autoComplete="email" value={email} onChangeText={setEmail}
            dica={tipo === "FORNECEDOR" ? "Obrigatório para pagar com Pix." : "Opcional, para receber os comprovantes."}
            erro={email && !emailValido ? "E-mail inválido." : undefined} />
          <Pressable accessibilityRole="checkbox" accessibilityState={{ checked: aceite }} onPress={() => setAceite(!aceite)}
            style={{ flexDirection: "row", gap: 12, alignItems: "flex-start", paddingVertical: 4 }}>
            <View style={{
              width: 22, height: 22, borderRadius: 5, borderWidth: 1.5, marginTop: 1, alignItems: "center", justifyContent: "center",
              borderColor: aceite ? cor.destaque : cor.linhaForte, backgroundColor: aceite ? cor.destaque : cor.superficie,
            }}>
              {aceite && <T style={{ color: cor.tinta, fontSize: 14, lineHeight: 16 }}>✓</T>}
            </View>
            <T style={{ flex: 1, fontSize: 14, color: cor.tinta2 }}>
              Li e aceito os{" "}
              <T style={{ fontSize: 14, textDecorationLine: "underline" }} onPress={abrirTermos}>termos de uso</T> e a{" "}
              <T style={{ fontSize: 14, textDecorationLine: "underline" }} onPress={abrirPrivacidade}>política de privacidade</T>.
              Meu telefone só aparece para a outra parte depois que o bico é pago.
            </T>
          </Pressable>
          <Botao titulo={tipo === "FORNECEDOR" ? "Criar conta para contratar" : "Criar conta para fazer bicos"} carregando={enviando}
            disabled={!nomeOk || !emailOk || !aceite} onPress={enviar} />
        </>
      )}
      <T v="pequeno">
        Entrou com o número errado?{" "}
        <T v="pequeno" style={{ textDecorationLine: "underline" }} onPress={() => sair()}>Sair</T>
      </T>
    </Tela>
  );
}

