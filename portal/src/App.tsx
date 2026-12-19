import { Navigate, Route, Routes, useLocation } from "react-router";
import type { TipoUsuario } from "@bikinho/api-client";
import { Carregando } from "./componentes/Estado";
import { Moldura } from "./componentes/Moldura";
import { AdminBicos } from "./paginas/AdminBicos";
import { AdminPainel } from "./paginas/AdminPainel";
import { AdminProfissoes } from "./paginas/AdminProfissoes";
import { AdminTaxas } from "./paginas/AdminTaxas";
import { AdminUsuarios } from "./paginas/AdminUsuarios";
import { BicosPerto } from "./paginas/BicosPerto";
import { Cadastro } from "./paginas/Cadastro";
import { Conta } from "./paginas/Conta";
import { Entrada, EntrarParaContinuar, PaginaEntrar } from "./paginas/Entrada";
import { Legal } from "./paginas/Legal";
import { MeusBicos } from "./paginas/MeusBicos";
import { MeusTrabalhos } from "./paginas/MeusTrabalhos";
import { PerfilPrestador } from "./paginas/PerfilPrestador";
import { PerfilPublico } from "./paginas/PerfilPublico";
import { Publicar } from "./paginas/Publicar";
import { useSessao } from "./sessao";

const INICIO: Record<TipoUsuario, string> = { FORNECEDOR: "/meus-bicos", PRESTADOR: "/bicos", ADMIN: "/admin" };

export function App() {
  const { carregando, me, expirou } = useSessao();
  const { pathname } = useLocation();
  // termos e privacidade são públicos: abrem logado ou não (link do cadastro, das lojas de app)
  if (pathname === "/termos" || pathname === "/privacidade") return <Legal />;
  if (carregando) return <main><Carregando /></main>;
  // Sem sessão: a página inicial só na raiz; numa URL privada, entrar e voltar para ela.
  if (!me) {
    if (pathname === "/") return <Entrada />;
    if (pathname === "/entrar") return <PaginaEntrar />;
    return <EntrarParaContinuar expirou={expirou} />;
  }
  if (!me.cadastroCompleto) return <Routes><Route path="*" element={<Cadastro />} /></Routes>;

  const tipo = me.tipo!;
  return (
    <Routes>
      <Route element={<Moldura />}>
        {tipo === "FORNECEDOR" && <>
          <Route path="/publicar" element={<Publicar />} />
          <Route path="/meus-bicos" element={<MeusBicos />} />
          <Route path="/conta" element={<Conta />} />
        </>}
        {tipo === "PRESTADOR" && <>
          <Route path="/bicos" element={<BicosPerto />} />
          <Route path="/trabalhos" element={<MeusTrabalhos />} />
          <Route path="/perfil" element={<PerfilPrestador />} />
        </>}
        {tipo === "ADMIN" && <>
          <Route path="/admin" element={<AdminPainel />} />
          <Route path="/admin/bicos" element={<AdminBicos />} />
          <Route path="/admin/taxas" element={<AdminTaxas />} />
          <Route path="/admin/profissoes" element={<AdminProfissoes />} />
          <Route path="/admin/usuarios" element={<AdminUsuarios />} />
        </>}
        <Route path="/prestadores/:id" element={<PerfilPublico />} />
        <Route path="*" element={<Navigate to={INICIO[tipo]} replace />} />
      </Route>
    </Routes>
  );
}
