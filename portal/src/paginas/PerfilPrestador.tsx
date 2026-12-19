import { useQuery } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { CampoLocalizacao, useLocalizacao } from "../componentes/Localizacao";
import { AvisoErro } from "../componentes/Erro";
import { Recebimento } from "../componentes/Recebimento";
import { Carregando } from "../componentes/Estado";
import { useToast } from "../componentes/Toast";
import { telefone } from "../formato";
import { useSessao } from "../sessao";
import { usePerfilPrestador, useSalvarArea, useSalvarProfissoes } from "./usePrestador";
import { EscolhaProfissoes } from "../componentes/Profissoes";
import { PainelPrivacidade } from "../componentes/Privacidade";
import { Vitrine } from "../componentes/Vitrine";

export function PerfilPrestador() {
  const { me } = useSessao();
  const toast = useToast();
  const navegar = useNavigate();
  const perfil = usePerfilPrestador();
  const recebimento = useQuery({ queryKey: ["recebimento"], queryFn: () => dados(api.GET("/api/v1/prestadores/me/recebimento")) });
  const salvarArea = useSalvarArea();

  const loc = useLocalizacao();
  const { setLocal } = loc;
  const [raio, setRaio] = useState(5);
  const primeiraVez = perfil.isSuccess && !perfil.data.area;

  useEffect(() => {
    const a = perfil.data?.area;
    if (a) {
      setRaio(a.raioKm ?? 5);
      setLocal({ cep: "", bairro: a.bairro ?? "", cidade: a.cidade ?? "", ponto: [a.lat!, a.lng!], precisao: "salvo" });
    }
  }, [perfil.data?.area, setLocal]);

  const profissoes = useSalvarProfissoes();

  function salvar(e: FormEvent) {
    e.preventDefault();
    const { ponto, bairro, cidade } = loc.local;
    if (!ponto) return toast("Informe o CEP de onde você sai ou use sua localização.");
    const [lat, lng] = ponto;
    salvarArea.mutate({ lat, lng, raioKm: raio, bairro: bairro.trim() || undefined, cidade: cidade || undefined }, {
      onSuccess: () => { toast("Área de atendimento salva."); if (primeiraVez) navegar("/bicos"); },
    });
  }

  if (perfil.isLoading) return <Carregando />;
  const minhas = perfil.data?.profissoes ?? [];
  // quem marcou só categorias antes das profissões continua recebendo bicos; o aviso pede para escolher as profissões
  const soCategorias = minhas.length === 0 && (perfil.data?.habilidades?.length ?? 0) > 0;
  const rep = perfil.data?.reputacao;

  return (
    <>
      <div className="cabeca">
        <h1>{me?.nome}</h1>
        <p className="sub">Prestador · {telefone(me?.telefone)}{rep?.avaliacoes ? ` · ${String(rep.media).replace(".", ",")} ★ em ${rep.avaliacoes} avaliaç${rep.avaliacoes > 1 ? "ões" : "ão"}` : ""}</p>
      </div>
      <Prontidao
        area={!!perfil.data?.area}
        profissoes={minhas.length > 0 || soCategorias}
        recebimento={recebimento.isSuccess ? (!recebimento.data.exigido || !!recebimento.data.conectado) : null}
      />
      <Recebimento />
      {primeiraVez && <div className="aviso info">Primeiro passo: diga de onde você sai e até onde topa ir. Depois os bicos do seu raio aparecem.</div>}
        <form className="painel area-atendimento" onSubmit={salvar}>
          <h2 style={{ marginBottom: 16 }}>Onde você atende</h2>
          <AvisoErro erro={salvarArea.error} />
          <p className="sub" style={{ marginBottom: 12 }}>De onde você sai: o CEP de casa serve. O endereço não aparece para ninguém.</p>
          <CampoLocalizacao loc={loc} rotuloBairro="Bairro de base" />
          <label className="campo">
            Raio de atendimento: <b>{raio} km</b>
            <input type="range" min={1} max={30} step={1} value={raio} onChange={(e) => setRaio(Number(e.target.value))} />
            <span className="dica">Até onde você topa ir para fazer um bico.</span>
          </label>
          <button className="btn bico" disabled={salvarArea.isPending || loc.buscando}>Salvar área</button>
        </form>
      <section className="painel" style={{ marginTop: 16 }} aria-labelledby="titulo-profissoes">
        <h2 id="titulo-profissoes" style={{ marginBottom: 6 }}>O que você faz</h2>
        <p className="sub" style={{ marginBottom: 14 }}>
          Marque todas as profissões em que você tem prática. Elas definem os bicos do filtro "Minhas habilidades" e os
          avisos de bico novo, e o contratante vê o que você faz.
        </p>
        {soCategorias && <div className="aviso info">Você tinha marcado tipos de serviço. Agora escolha suas profissões para receber os bicos certos.</div>}
        <AvisoErro erro={profissoes.error} />
        <EscolhaProfissoes selecionadas={minhas} onChange={(ids) => profissoes.mutate(ids)} />
      </section>
      <div style={{ marginTop: 16 }}><Vitrine perfil={perfil.data?.profissional} meuId={me?.id} /></div>
      <div style={{ marginTop: 16 }}><PainelPrivacidade /></div>
    </>
  );
}

/** Checklist de prontidão: a conta só fica "pronta para trabalhar" com os três itens feitos. */
function Prontidao({ area, profissoes, recebimento }: { area: boolean; profissoes: boolean; recebimento: boolean | null }) {
  if (recebimento === null) return null;
  const itens: Array<[boolean, string, string]> = [
    [area, "Onde você atende", "CEP de onde você sai e o raio que topa ir."],
    [profissoes, "O que você faz", "Pelo menos uma profissão em que você tem prática."],
    [recebimento, "Mercado Pago conectado", "Onde cai o dinheiro de cada bico."],
  ];
  const feitos = itens.filter(([ok]) => ok).length;
  const pronto = feitos === itens.length;
  return (
    <section className={`painel prontidao${pronto ? " pronto" : ""}`} aria-label="Prontidão para trabalhar">
      <div className="prontidao-cab">
        <h2>{pronto ? "Pronto para trabalhar" : "Falta pouco para começar"}</h2>
        <span className="status">{feitos} de {itens.length}</span>
      </div>
      {!pronto && <p className="sub">Complete os itens abaixo para aceitar bicos perto de você.</p>}
      <ul>
        {itens.map(([ok, titulo, dica]) => (
          <li key={titulo} className={ok ? "ok" : ""}>
            <span aria-hidden="true">{ok ? "✓" : ""}</span>
            <div><b>{titulo}</b>{!ok && <small>{dica}</small>}</div>
            <span className="sr">{ok ? "feito" : "pendente"}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}
