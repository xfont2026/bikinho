import { useState } from "react";
import { View } from "react-native";
import { api, dados } from "@/api";
import { AjustePush } from "@/componentes/AvisosPush";
import { CartaoPrivacidade } from "@/componentes/Privacidade";
import { useToast } from "@/componentes/Toast";
import { Aviso, Botao, Campo, Cartao, T, Tela } from "@/componentes/ui";
import { telefone } from "@/formato";
import { useSessao } from "@/sessao";

export default function Conta() {
  const { me, atualizarMe, sair } = useSessao();
  const toast = useToast();
  const [nome, setNome] = useState(me?.nome ?? "");
  const [email, setEmail] = useState(me?.email ?? "");
  const [erro, setErro] = useState<unknown>(null);
  const [salvando, setSalvando] = useState(false);
  const emailOk = !email || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);

  async function salvar() {
    setErro(null);
    setSalvando(true);
    try {
      await dados(api.PUT("/api/v1/me", { body: { nome: nome.trim(), email: email.trim() || undefined } }));
      await atualizarMe();
      toast("Dados atualizados.");
    } catch (x) {
      setErro(x);
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Tela titulo={me?.nome ?? "Conta"} sub={`Contratante  ·  ${telefone(me?.telefone)}`}>
      <Cartao style={{ gap: 14 }}>
        <T v="h2">Seus dados</T>
        <Aviso erro={erro} />
        {!me?.email && <Aviso tipo="info">Cadastre seu e-mail: ele é obrigatório para pagar com Pix.</Aviso>}
        <Campo rotulo="Nome ou empresa" value={nome} onChangeText={setNome} maxLength={80} autoComplete="name" />
        <Campo rotulo="E-mail" value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none"
          autoComplete="email" erro={emailOk ? undefined : "E-mail inválido."} dica="Para o Pix e os comprovantes." />
        <Botao titulo="Salvar" tipo="tinta" carregando={salvando} disabled={nome.trim().length < 2 || !emailOk} onPress={salvar} />
      </Cartao>

      <Cartao style={{ gap: 10 }}>
        <T v="h2">Como funciona</T>
        {[
          "Você publica o bico com o valor estimado.",
          "Alguém do bairro aceita.",
          "Você paga o Pix e o bico fica confirmado.",
          "O prestador faz o serviço e marca como concluído.",
          "Você confirma e avalia, e o pagamento é liberado. Sem resposta em 48 h, a confirmação é automática. Se algo deu errado, conteste.",
        ].map((t, i) => (
          <View key={i} style={{ flexDirection: "row", gap: 10 }}>
            <T style={{ fontSize: 15, width: 18 }}>{i + 1}.</T>
            <T style={{ fontSize: 15, flex: 1 }}>{t}</T>
          </View>
        ))}
      </Cartao>

      <AjustePush contratante />
      <CartaoPrivacidade />
      <Botao titulo="Sair da conta" tipo="contorno" onPress={() => sair()} />
    </Tela>
  );
}
