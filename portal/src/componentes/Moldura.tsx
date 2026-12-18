import { useQuery } from "@tanstack/react-query";
import { NavLink, Outlet } from "react-router";
import type { TipoUsuario } from "@bikinho/api-client";
import { api, dados } from "../api";
import { useSessao } from "../sessao";
import { Marca } from "./Marca";
import { LinkSuporte } from "./Suporte";

const ABAS: Record<TipoUsuario, Array<[string, string]>> = {
  FORNECEDOR: [["/publicar", "Publicar bico"], ["/meus-bicos", "Meus bicos"], ["/conta", "Conta"]],
  PRESTADOR: [["/bicos", "Bicos perto"], ["/trabalhos", "Meus trabalhos"], ["/perfil", "Perfil"]],
  ADMIN: [["/admin", "Painel"], ["/admin/bicos", "Bicos"], ["/admin/taxas", "Categorias e taxas"], ["/admin/profissoes", "Profissões"], ["/admin/usuarios", "Usuários"]],
};

const PERFIL: Record<TipoUsuario, string> = { FORNECEDOR: "Contratante", PRESTADOR: "Prestador", ADMIN: "Plataforma" };

export function Moldura() {
  const { me, sair } = useSessao();
  const tipo = me!.tipo!;
  // Contador na aba: bicos esperando uma ação sua (pagar/confirmar ou concluir).
  const meus = useQuery({
    queryKey: ["bicos", "meus"],
    queryFn: () => dados(api.GET("/api/v1/bicos/meus", { params: { query: { limite: 100 } } })),
    enabled: tipo !== "ADMIN",
  });
  const pendentes = (meus.data?.itens ?? []).filter((b) =>
    (b.acoes ?? []).some((a) => ["pagar", "confirmar", "concluir"].includes(a))).length;

  return (
    <>
      <header className="topo">
        <Marca escura />
        <div className="quem">
          <div style={{ textAlign: "right" }}>
            {me!.nome}
            <small>{PERFIL[tipo]}</small>
          </div>
          <LinkSuporte className="btn contorno sm" assunto={`Ajuda: conta ${PERFIL[tipo].toLowerCase()}`}>Ajuda</LinkSuporte>
          <button type="button" className="btn contorno sm" onClick={() => sair()}>Sair</button>
        </div>
      </header>
      <nav className="abas" aria-label="Seções">
          {ABAS[tipo].map(([para, rotulo]) => (
            <NavLink key={para} to={para} end>
              {rotulo}
              {(para === "/meus-bicos" || para === "/trabalhos") && pendentes > 0 && (
                <span className="contador" aria-label={`${pendentes} esperando você`}>{pendentes}</span>
              )}
            </NavLink>
          ))}
      </nav>
      <main><Outlet /></main>
    </>
  );
}
