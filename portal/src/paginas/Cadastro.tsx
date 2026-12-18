import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { useNavigate } from "react-router";
import { z } from "zod";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Marca } from "../componentes/Marca";
import { papelEscolhido } from "./Entrada";
import { useSessao } from "../sessao";

const esquema = z.object({
  nome: z.string().trim().min(2, "Informe seu nome ou o da empresa.").max(80),
  email: z.union([z.literal(""), z.email("E-mail inválido.")]),
  consentimento: z.literal(true, { error: "É preciso aceitar para continuar." }),
});
type Form = z.infer<typeof esquema>;

export function Cadastro() {
  const { atualizarMe } = useSessao();
  const navegar = useNavigate();
  const [tipo, setTipo] = useState<"PRESTADOR" | "FORNECEDOR">(() => papelEscolhido() ?? "PRESTADOR");
  const [erro, setErro] = useState<unknown>(null);
  const { register, handleSubmit, formState } = useForm<Form>({ resolver: zodResolver(esquema), defaultValues: { email: "" } });

  async function enviar(f: Form) {
    setErro(null);
    try {
      await dados(api.POST("/api/v1/me/cadastro", {
        body: { tipo, nome: f.nome, email: f.email || undefined, consentimento: f.consentimento },
      }));
      await atualizarMe();
      navegar(tipo === "PRESTADOR" ? "/perfil" : "/publicar", { replace: true });
    } catch (x) {
      setErro(x);
    }
  }

  const e = formState.errors;
  return (
    <div className="inicio">
      <header className="inicio-topo"><div className="faixa"><Marca escura /></div></header>
      <main className="heroi cadastro">
        <div className="faixa heroi-grade">
          <div className="heroi-texto aparece">
            <h1 className="menor">Falta pouco.<span>Bora pro primeiro bico<i>?</i></span></h1>
            <p className="texto">Escolha como vai usar. Dá para ter uma conta de cada tipo com números diferentes.</p>
          </div>
          <div className="heroi-cartao aparece depois">
            <div className="moldura-lima" aria-hidden="true" />
            <div className="cartao-entrar">
        <form onSubmit={handleSubmit(enviar)} noValidate>
          <div className="cartao-cab">
            <p className="sobretitulo">Criar conta</p>
            <h2>Como você vai usar o bikinho?</h2>
          </div>
          <div className="segmentado" role="group" aria-label="Tipo de conta">
            <button type="button" aria-pressed={tipo === "PRESTADOR"} onClick={() => setTipo("PRESTADOR")}>Quero fazer bicos<small>Ver serviços perto e ganhar</small></button>
            <button type="button" aria-pressed={tipo === "FORNECEDOR"} onClick={() => setTipo("FORNECEDOR")}>Quero contratar<small>Publicar um serviço</small></button>
          </div>
          <AvisoErro erro={erro} />
          <label className="campo">
            {tipo === "PRESTADOR" ? "Nome completo" : "Seu nome ou da empresa"}
            <input autoComplete="name" {...register("nome")} />
            {e.nome && <span className="erro">{e.nome.message}</span>}
          </label>
          <label className="campo">
            <span className="rotulo">E-mail <span className="dica">opcional, para recibos</span></span>
            <input type="email" autoComplete="email" {...register("email")} />
            {e.email && <span className="erro">{e.email.message}</span>}
          </label>
          <label className="check">
            <input type="checkbox" {...register("consentimento")} />
            <span>Li e aceito os <a href="/termos" target="_blank" rel="noreferrer">termos de uso</a> e a <a href="/privacidade" target="_blank" rel="noreferrer">política de privacidade</a>. Meu telefone e endereço só são mostrados à outra parte depois que o bico é pago.</span>
          </label>
          {e.consentimento && <p className="campo"><span className="erro">{e.consentimento.message}</span></p>}
          <button className="btn bico grande largo" disabled={formState.isSubmitting}>Criar conta</button>
        </form>
            </div>
          </div>
        </div>
      </main>
    </div>
  );
}
