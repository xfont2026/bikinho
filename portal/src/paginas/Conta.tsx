import { useState, type FormEvent } from "react";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { PainelPrivacidade } from "../componentes/Privacidade";
import { useToast } from "../componentes/Toast";
import { telefone } from "../formato";
import { useSessao } from "../sessao";

export function Conta() {
  const { me, atualizarMe } = useSessao();
  const toast = useToast();
  const [nome, setNome] = useState(me?.nome ?? "");
  const [email, setEmail] = useState(me?.email ?? "");
  const [erro, setErro] = useState<unknown>(null);

  async function salvar(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    try {
      await dados(api.PUT("/api/v1/me", { body: { nome, email: email || undefined } }));
      await atualizarMe();
      toast("Dados atualizados.");
    } catch (x) {
      setErro(x);
    }
  }

  return (
    <>
      <div className="cabeca"><h1>{me?.nome}</h1><p className="sub">Contratante · {telefone(me?.telefone)}</p></div>
      <div className="duas">
        <form className="painel" onSubmit={salvar}>
          <h2 style={{ marginBottom: 16 }}>Seus dados</h2>
          <AvisoErro erro={erro} />
          <label className="campo">Nome ou empresa<input required maxLength={80} value={nome} onChange={(e) => setNome(e.target.value)} /></label>
          <label className="campo">E-mail<input type="email" value={email} onChange={(e) => setEmail(e.target.value)} /></label>
          <button className="btn ceu">Salvar</button>
        </form>
        <div className="painel">
          <h2 style={{ marginBottom: 12 }}>Como funciona</h2>
          <ol style={{ margin: 0, paddingLeft: 20, display: "flex", flexDirection: "column", gap: 8 }}>
            <li>Você publica o bico com o valor estimado.</li>
            <li>Um prestador do bairro aceita.</li>
            <li>Você paga; o valor fica retido pela plataforma.</li>
            <li>O prestador faz o serviço e marca como concluído.</li>
            <li>Você confirma e avalia; o pagamento é liberado. Sem resposta em 48 h, a confirmação é automática.</li>
          </ol>
        </div>
      </div>
      <div style={{ marginTop: 16 }}><PainelPrivacidade /></div>
    </>
  );
}
