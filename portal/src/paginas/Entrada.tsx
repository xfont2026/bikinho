import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Marca } from "../componentes/Marca";
import { useSessao } from "../sessao";

/** Tela azul do passarinho: login por código no celular, sem senha. */
export function Entrada() {
  const { entrar } = useSessao();
  const navegar = useNavigate();
  const [etapa, setEtapa] = useState<"telefone" | "codigo">("telefone");
  const [telefone, setTelefone] = useState("");
  const [codigo, setCodigo] = useState("");
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  const [codigoDev, setCodigoDev] = useState<string | null>(null);

  async function pedirCodigo(e?: FormEvent) {
    e?.preventDefault();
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

  async function confirmar(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    setEnviando(true);
    try {
      const me = await entrar(telefone, codigo);
      navegar(me.cadastroCompleto ? "/" : "/cadastro", { replace: true });
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="entrada">
      <section className="lado">
        <Marca />
        <div className="chamada">
          <p className="lema">de bico em bico,<br /><em>o bolso enche.</em></p>
          <p className="texto">
            Pequenos serviços no seu bairro. Quem precisa publica, quem mora perto faz, e o dinheiro só sai depois que o serviço é confirmado.
          </p>
        </div>
        <ol className="como" aria-label="Como funciona">
          <li><b>Publica</b>Diz o que precisa e vê o preço na hora.</li>
          <li><b>Alguém perto aceita</b>Você paga e o valor fica guardado.</li>
          <li><b>Confirma e libera</b>Serviço feito, o prestador recebe.</li>
        </ol>
      </section>

      <section className="cartao">
        {etapa === "telefone" ? (
          <form onSubmit={pedirCodigo}>
            <h2>Entrar ou criar conta</h2>
            <p className="sub">Mandamos um código para o seu celular. Sem senha para lembrar.</p>
            <AvisoErro erro={erro} />
            <label className="campo">
              Celular com DDD
              <input type="tel" inputMode="tel" autoComplete="tel-national" required placeholder="(11) 98888-1020"
                value={telefone} onChange={(e) => setTelefone(e.target.value)} />
            </label>
            <button className="btn bico largo" disabled={enviando}>{enviando ? "Enviando…" : "Receber código"}</button>
          </form>
        ) : (
          <form onSubmit={confirmar}>
            <h2>Digite o código</h2>
            <p className="sub">Enviamos 6 números para {telefone}. Vale por 5 minutos.</p>
            {codigoDev && (
              <div className="aviso info">Modo de desenvolvimento: o código é <b>{codigoDev}</b> e já está preenchido.</div>
            )}
            <AvisoErro erro={erro} />
            <label className="campo">
              Código
              <input className="codigo-input" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required
                value={codigo} onChange={(e) => setCodigo(e.target.value.replace(/\D/g, ""))} autoFocus />
            </label>
            <button className="btn bico largo" disabled={enviando || codigo.length !== 6}>{enviando ? "Entrando…" : "Entrar"}</button>
            <div style={{ display: "flex", justifyContent: "space-between", marginTop: 12 }}>
              <button type="button" className="link-btn" onClick={() => { setEtapa("telefone"); setCodigo(""); }}>Trocar número</button>
              <button type="button" className="link-btn" onClick={() => pedirCodigo()} disabled={enviando}>Reenviar código</button>
            </div>
          </form>
        )}
      </section>
    </div>
  );
}
