import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useMemo, useState, type FormEvent } from "react";
import type { CategoriaAdmin, ProfissaoAdmin } from "@bikinho/api-client";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { normalizar } from "../componentes/Profissoes";
import { useToast } from "../componentes/Toast";
import { slug } from "./AdminTaxas";

/** Recarrega tudo que mostra profissões: a lista do admin, o catálogo público e o perfil de quem está vendo. */
function useRecarregar() {
  const qc = useQueryClient();
  return () => { for (const k of [["admin", "profissoes"], ["profissoes"]]) qc.invalidateQueries({ queryKey: k }); };
}

function LinhaProfissao({ p, categorias }: { p: ProfissaoAdmin; categorias: CategoriaAdmin[] }) {
  const toast = useToast();
  const recarregar = useRecarregar();
  const [nome, setNome] = useState(p.nome ?? "");
  const [categoriaId, setCategoriaId] = useState(p.categoriaId ?? "");
  const m = useMutation({
    mutationFn: (ativa: boolean) => dados(api.PUT("/api/v1/admin/profissoes/{id}", {
      params: { path: { id: p.id! } },
      body: { nome: nome.trim(), categoriaId, ordem: p.ordem, ativa },
    })),
    onSuccess: (r) => { toast(`${r.nome} ${r.ativa ? "salva" : "desativada"}.`); recarregar(); },
    onError: () => toast("Não foi possível salvar."),
  });
  const mudou = nome.trim() !== p.nome || categoriaId !== p.categoriaId;
  return (
    <tr className={p.ativa ? "" : "inativa"}>
      <td data-l="Profissão"><input className="largo-nome" value={nome} maxLength={60} aria-label={`Nome de ${p.nome}`} onChange={(e) => setNome(e.target.value)} /></td>
      <td data-l="Categoria">
        <select value={categoriaId} aria-label={`Categoria de ${p.nome}`} onChange={(e) => setCategoriaId(e.target.value)}>
          {categorias.map((c) => <option key={c.id} value={c.id}>{c.nome}{c.ativa ? "" : " (inativa)"}</option>)}
        </select>
      </td>
      <td data-l="Prestadores" className="n">{p.prestadores}</td>
      <td data-l="" className="n" style={{ display: "flex", gap: 8, justifyContent: "flex-end" }}>
        <button type="button" className="btn ceu sm" disabled={!mudou || !nome.trim() || m.isPending} onClick={() => m.mutate(p.ativa ?? true)}>Salvar</button>
        <button type="button" className="btn contorno sm" disabled={m.isPending} onClick={() => m.mutate(!p.ativa)}>{p.ativa ? "Desativar" : "Ativar"}</button>
      </td>
    </tr>
  );
}

export function AdminProfissoes() {
  const toast = useToast();
  const recarregar = useRecarregar();
  const profs = useQuery({ queryKey: ["admin", "profissoes"], queryFn: () => dados(api.GET("/api/v1/admin/profissoes")) });
  const cats = useQuery({ queryKey: ["admin", "categorias"], queryFn: () => dados(api.GET("/api/v1/admin/categorias")) });
  const [busca, setBusca] = useState("");

  const [nome, setNome] = useState("");
  const [id, setId] = useState("");
  const [categoriaId, setCategoriaId] = useState("");
  const criar = useMutation({
    mutationFn: () => dados(api.POST("/api/v1/admin/profissoes", {
      body: { id: id || slug(nome), nome: nome.trim(), categoriaId: categoriaId || cats.data![0].id!, ordem: 100 },
    })),
    onSuccess: (p) => { toast(`${p.nome} criada. Já aparece para prestadores e contratantes.`); setNome(""); setId(""); recarregar(); },
  });

  // agrupa por grupo › categoria, na ordem das categorias
  const secoes = useMemo(() => {
    const termo = normalizar(busca.trim());
    return (cats.data ?? []).map((c) => ({
      c,
      itens: (profs.data ?? []).filter((p) => p.categoriaId === c.id && (!termo || normalizar(`${p.nome} ${c.nome} ${c.grupo}`).includes(termo))),
    })).filter((s) => s.itens.length > 0);
  }, [cats.data, profs.data, busca]);

  const ativas = profs.data?.filter((p) => p.ativa).length ?? 0;

  function enviar(e: FormEvent) { e.preventDefault(); criar.mutate(); }

  return (
    <>
      <div className="cabeca">
        <h1>Profissões</h1>
        <p className="sub">
          O que os prestadores marcam no perfil e o que o contratante escolhe ao publicar. Cada profissão fica numa categoria,
          que define o preço e quem recebe o aviso. {ativas} ativas.
        </p>
      </div>
      <form className="painel" style={{ marginBottom: 22 }} onSubmit={enviar}>
        <h2 style={{ marginBottom: 12 }}>Nova profissão</h2>
        <AvisoErro erro={criar.error} />
        <div className="linha2">
          <label className="campo">Nome<input required maxLength={60} value={nome} onChange={(e) => setNome(e.target.value)} placeholder="Ex.: Podador de árvores" /></label>
          <label className="campo">Categoria
            <select required value={categoriaId || cats.data?.[0]?.id || ""} onChange={(e) => setCategoriaId(e.target.value)}>
              {cats.data?.map((c) => <option key={c.id} value={c.id}>{c.grupo} › {c.nome}</option>)}
            </select>
          </label>
        </div>
        <label className="campo" style={{ maxWidth: 420 }}>Identificador
          <input maxLength={60} pattern="[a-z0-9-]{2,60}" value={id} placeholder={slug(nome) || "podador-arvores"} onChange={(e) => setId(e.target.value)} />
          <span className="dica">Não muda depois. Deixe vazio para usar o sugerido.</span>
        </label>
        <button className="btn ceu" disabled={criar.isPending || !nome.trim() || !cats.data?.length}>Criar profissão</button>
      </form>
      <div className="painel">
        <div className="linha-busca">
          <h2>Todas as profissões</h2>
          <input type="search" placeholder="Buscar" value={busca} onChange={(e) => setBusca(e.target.value)} aria-label="Buscar profissão" />
        </div>
        <AvisoErro erro={profs.error ?? cats.error} />
        <p className="sub" style={{ margin: "6px 0 12px" }}>
          Desativar tira a profissão das escolhas sem apagar de quem já marcou. Mudar a categoria vale para os próximos bicos;
          quem já marcou a profissão passa a receber os avisos da categoria nova quando salvar o perfil de novo.
        </p>
        {secoes.map(({ c, itens }) => (
          <section key={c.id} className="secao-profissoes">
            <h3>{c.grupo} › {c.nome}{!c.ativa && <small className="sub"> · categoria inativa</small>}</h3>
            <div className="rolagem">
              <table className="empilha">
                <thead><tr><th>Profissão</th><th>Categoria</th><th className="n">Prestadores</th><th className="n"><span className="sr">Ações</span></th></tr></thead>
                <tbody>
                  {itens.map((p) => <LinhaProfissao key={`${p.id}-${p.nome}-${p.categoriaId}-${p.ativa}`} p={p} categorias={cats.data ?? []} />)}
                </tbody>
              </table>
            </div>
          </section>
        ))}
      </div>
    </>
  );
}
