import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link, NavLink, Outlet, useLocation } from "react-router";
import type { TipoUsuario } from "@bikinho/api-client";
import { api, dados } from "../api";
import { useSessao } from "../sessao";
import { Icone, type NomeIcone } from "./Icone";
import { Marca } from "./Marca";
import { EMAIL_SUPORTE } from "./Suporte";

type Item = { para: string; rotulo: string; icone: NomeIcone; contador?: boolean; principal?: boolean };
type Secao = { titulo: string; itens: Item[] };

/**
 * Menu lateral: todas as telas do papel, em seções. "principal" também vai para a barra de baixo no celular;
 * "contador" mostra quantos bicos esperam uma ação sua.
 */
const MENU: Record<TipoUsuario, Secao[]> = {
  FORNECEDOR: [
    { titulo: "Contratar", itens: [
      { para: "/publicar", rotulo: "Publicar bico", icone: "mais", principal: true },
      { para: "/meus-bicos", rotulo: "Meus bicos", icone: "prancheta", contador: true, principal: true },
    ] },
    { titulo: "Minha conta", itens: [{ para: "/conta", rotulo: "Conta e dados", icone: "chave", principal: true }] },
  ],
  PRESTADOR: [
    { titulo: "Trabalho", itens: [
      { para: "/bicos", rotulo: "Bicos perto", icone: "pino", principal: true },
      { para: "/trabalhos", rotulo: "Meus trabalhos", icone: "prancheta", contador: true, principal: true },
    ] },
    { titulo: "Minha conta", itens: [{ para: "/perfil", rotulo: "Perfil e profissões", icone: "martelo", principal: true }] },
  ],
  ADMIN: [
    { titulo: "Operação", itens: [
      { para: "/admin", rotulo: "Painel", icone: "grade", principal: true },
      { para: "/admin/bicos", rotulo: "Bicos e disputas", icone: "prancheta", principal: true },
      { para: "/admin/usuarios", rotulo: "Usuários", icone: "pessoas", principal: true },
    ] },
    { titulo: "Catálogo", itens: [
      { para: "/admin/taxas", rotulo: "Categorias e taxas", icone: "carteira" },
      { para: "/admin/profissoes", rotulo: "Profissões", icone: "martelo" },
    ] },
  ],
};

const PERFIL: Record<TipoUsuario, string> = { FORNECEDOR: "Contratante", PRESTADOR: "Prestador", ADMIN: "Plataforma" };

function iniciais(nome?: string) {
  const p = (nome ?? "").trim().split(/\s+/).filter(Boolean);
  return ((p[0]?.[0] ?? "") + (p.length > 1 ? p[p.length - 1][0] : "")).toUpperCase() || "?";
}

export function Moldura() {
  const { me, sair } = useSessao();
  const tipo = me!.tipo!;
  const { pathname } = useLocation();
  const [aberto, setAberto] = useState(false);
  // fecha a gaveta do celular ao trocar de tela
  useEffect(() => { setAberto(false); }, [pathname]);
  useEffect(() => {
    if (!aberto) return;
    const esc = (e: KeyboardEvent) => { if (e.key === "Escape") setAberto(false); };
    window.addEventListener("keydown", esc);
    return () => window.removeEventListener("keydown", esc);
  }, [aberto]);

  // Contador: bicos esperando uma ação sua (pagar/confirmar ou concluir).
  const meus = useQuery({
    queryKey: ["bicos", "meus"],
    queryFn: () => dados(api.GET("/api/v1/bicos/meus", { params: { query: { limite: 100 } } })),
    enabled: tipo !== "ADMIN",
  });
  const pendentes = (meus.data?.itens ?? []).filter((b) =>
    (b.acoes ?? []).some((a) => ["pagar", "confirmar", "concluir"].includes(a))).length;

  const secoes = MENU[tipo];
  const contador = (it: Item) => it.contador && pendentes > 0
    ? <span className="contador" aria-label={`${pendentes} esperando você`}>{pendentes}</span> : null;

  return (
    <div className={`app-moldura${aberto ? " menu-aberto" : ""}`}>
      <header className="topo-movel">
        <button type="button" className="botao-menu" aria-label="Abrir menu" aria-expanded={aberto} aria-controls="menu-lateral"
          onClick={() => setAberto(true)}>
          <Icone nome="menu" tamanho={22} />
          {pendentes > 0 && <span className="ponto" aria-hidden="true" />}
        </button>
        <Marca escura />
      </header>

      <div className="veu" aria-hidden="true" onClick={() => setAberto(false)} />

      <aside id="menu-lateral" className="lateral" aria-label="Menu">
        <div className="lateral-topo">
          <Marca escura />
          <button type="button" className="botao-menu fechar" aria-label="Fechar menu" onClick={() => setAberto(false)}>
            <Icone nome="fechar" tamanho={22} />
          </button>
        </div>
        <nav className="lateral-nav">
          {secoes.map((s) => (
            <div key={s.titulo} className="lateral-secao">
              <h5>{s.titulo}</h5>
              {s.itens.map((it) => (
                <NavLink key={it.para} to={it.para} end>
                  <Icone nome={it.icone} />
                  <span>{it.rotulo}</span>
                  {contador(it)}
                </NavLink>
              ))}
            </div>
          ))}
          <div className="lateral-secao">
            <h5>Ajuda e confiança</h5>
            <a href={`mailto:${EMAIL_SUPORTE}?subject=${encodeURIComponent(`Ajuda: conta ${PERFIL[tipo].toLowerCase()}`)}`}>
              <Icone nome="ajuda" /><span>Falar com o suporte</span>
            </a>
            <Link to="/termos"><Icone nome="livro" /><span>Termos de uso</span></Link>
            <Link to="/privacidade"><Icone nome="cadeado" /><span>Privacidade</span></Link>
          </div>
        </nav>
        <div className="lateral-pe">
          <span className="avatar" aria-hidden="true">{iniciais(me!.nome)}</span>
          <div className="quem">
            <b>{me!.nome}</b>
            <small>{PERFIL[tipo]}</small>
          </div>
          <button type="button" className="botao-menu" aria-label="Sair" title="Sair" onClick={() => sair()}>
            <Icone nome="sair" />
          </button>
        </div>
      </aside>

      <main className="app-conteudo"><Outlet /></main>

      {/* celular: as telas principais também ficam na barra de baixo */}
      <nav className="barra-baixo" aria-label="Atalhos">
        {secoes.flatMap((s) => s.itens).filter((it) => it.principal).map((it) => (
          <NavLink key={it.para} to={it.para} end>
            <Icone nome={it.icone} />
            <span>{it.rotulo.split(" e ")[0]}</span>
            {contador(it)}
          </NavLink>
        ))}
      </nav>
    </div>
  );
}
