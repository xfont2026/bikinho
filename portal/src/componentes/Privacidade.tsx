import { useState } from "react";
import { Link } from "react-router";
import { api, dados } from "../api";
import { useSessao } from "../sessao";
import { AvisoErro } from "./Erro";

/** Direitos do titular no próprio portal: baixar os dados e excluir a conta (LGPD art. 18). */
export function PainelPrivacidade() {
  const { sair } = useSessao();
  const [erro, setErro] = useState<unknown>(null);
  const [baixando, setBaixando] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [texto, setTexto] = useState("");
  const [excluindo, setExcluindo] = useState(false);

  async function baixar() {
    setErro(null);
    setBaixando(true);
    try {
      const d = await dados(api.GET("/api/v1/me/dados"));
      const url = URL.createObjectURL(new Blob([JSON.stringify(d, null, 2)], { type: "application/json" }));
      const a = Object.assign(document.createElement("a"), { href: url, download: "meus-dados-bikinho.json" });
      a.click();
      URL.revokeObjectURL(url);
    } catch (x) {
      setErro(x);
    } finally {
      setBaixando(false);
    }
  }

  async function excluir() {
    setErro(null);
    setExcluindo(true);
    try {
      await dados(api.DELETE("/api/v1/me"));
      await sair();
    } catch (x) {
      setErro(x);
      setExcluindo(false);
    }
  }

  return (
    <section className="painel" aria-labelledby="privacidade-titulo">
      <h2 id="privacidade-titulo" style={{ marginBottom: 8 }}>Privacidade</h2>
      <p className="sub" style={{ marginBottom: 14 }}>
        Veja a <Link to="/privacidade" target="_blank">política de privacidade</Link> e os{" "}
        <Link to="/termos" target="_blank">termos de uso</Link>.
      </p>
      <AvisoErro erro={erro} />
      <div style={{ display: "flex", flexWrap: "wrap", gap: 8 }}>
        <button type="button" className="btn contorno sm" disabled={baixando} onClick={baixar}>
          {baixando ? "Preparando…" : "Baixar meus dados"}
        </button>
        {!confirmando && (
          <button type="button" className="btn perigo sm" onClick={() => setConfirmando(true)}>Excluir minha conta</button>
        )}
      </div>
      {confirmando && (
        <div className="excluir-conta">
          <p>
            <b>Excluir a conta é definitivo.</b> Seu nome, telefone, e-mail e endereços são apagados, bicos abertos são
            cancelados e você sai do portal. Bicos e pagamentos já feitos ficam guardados sem os seus dados, como a lei
            exige. Bicos em andamento precisam ser concluídos ou cancelados antes.
          </p>
          <label className="campo">
            Digite EXCLUIR para confirmar
            <input value={texto} onChange={(e) => setTexto(e.target.value)} autoComplete="off" />
          </label>
          <div style={{ display: "flex", gap: 8 }}>
            <button type="button" className="btn perigo sm" disabled={texto.trim().toUpperCase() !== "EXCLUIR" || excluindo}
              onClick={excluir}>{excluindo ? "Excluindo…" : "Excluir definitivamente"}</button>
            <button type="button" className="btn contorno sm" disabled={excluindo}
              onClick={() => { setConfirmando(false); setTexto(""); }}>Voltar</button>
          </div>
        </div>
      )}
    </section>
  );
}
