import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import type { CategoriaAdmin } from "@bikinho/api-client";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { useToast } from "../componentes/Toast";
import { reais } from "../formato";

function LinhaCategoria({ c }: { c: CategoriaAdmin }) {
  const qc = useQueryClient();
  const toast = useToast();
  const [preco, setPreco] = useState((c.precoUnidadeCentavos ?? 0) / 100);
  const [minimo, setMinimo] = useState((c.minimoCentavos ?? 0) / 100);
  const [grupo, setGrupo] = useState(c.grupo ?? "");
  const m = useMutation({
    mutationFn: (ativa: boolean) => dados(api.PUT("/api/v1/admin/categorias/{id}", {
      params: { path: { id: c.id! } },
      // exemplos e ordem vão de volta como estão: o PUT grava tudo o que recebe
      body: {
        nome: c.nome!, unidade: c.unidade!, precoUnidadeCentavos: Math.round(preco * 100), minimoCentavos: Math.round(minimo * 100),
        ativa, exemplos: c.exemplos, grupo: grupo.trim() || undefined, ordem: c.ordem,
      },
    })),
    onSuccess: () => {
      toast(`${c.nome} atualizada.`);
      for (const k of [["admin", "categorias"], ["categorias"], ["profissoes"]]) qc.invalidateQueries({ queryKey: k });
    },
    onError: () => toast("Não foi possível salvar."),
  });
  const mudou = Math.round(preco * 100) !== c.precoUnidadeCentavos || Math.round(minimo * 100) !== c.minimoCentavos
    || grupo.trim() !== (c.grupo ?? "");
  return (
    <tr>
      <td data-l="Categoria">{c.nome}{!c.ativa && <small className="sub"> · inativa</small>}</td>
      <td data-l="Grupo"><input className="largo-grupo" value={grupo} maxLength={60} list="grupos-categoria" aria-label={`Grupo de ${c.nome}`} onChange={(e) => setGrupo(e.target.value)} /></td>
      <td data-l="Unidade">{c.unidade}</td>
      <td data-l="Preço por unidade (R$)" className="n"><input type="number" min={0} step={0.5} value={preco} aria-label={`Preço por ${c.unidade} de ${c.nome}`} onChange={(e) => setPreco(Number(e.target.value))} /></td>
      <td data-l="Mínimo (R$)" className="n"><input type="number" min={0} step={5} value={minimo} aria-label={`Mínimo de ${c.nome}`} onChange={(e) => setMinimo(Number(e.target.value))} /></td>
      <td data-l="" className="n" style={{ display: "flex", gap: 8, justifyContent: "flex-end" }}>
        <button type="button" className="btn ceu sm" disabled={!mudou || m.isPending} onClick={() => m.mutate(c.ativa ?? true)}>Salvar</button>
        <button type="button" className="btn contorno sm" disabled={m.isPending} onClick={() => m.mutate(!c.ativa)}>{c.ativa ? "Desativar" : "Ativar"}</button>
      </td>
    </tr>
  );
}

export function AdminTaxas() {
  const qc = useQueryClient();
  const toast = useToast();
  const taxa = useQuery({ queryKey: ["admin", "taxa"], queryFn: () => dados(api.GET("/api/v1/admin/taxas")) });
  const cats = useQuery({ queryKey: ["admin", "categorias"], queryFn: () => dados(api.GET("/api/v1/admin/categorias")) });
  const [tp, setTp] = useState(12);
  const [tc, setTc] = useState(5);
  useEffect(() => {
    if (taxa.data) { setTp(Number(taxa.data.comissaoPrestadorPct)); setTc(Number(taxa.data.taxaContratantePct)); }
  }, [taxa.data]);

  const salvar = useMutation({
    mutationFn: () => dados(api.PUT("/api/v1/admin/taxas", { body: { comissaoPrestadorPct: tp, taxaContratantePct: tc } })),
    onSuccess: () => { toast("Taxas atualizadas. Valem para os próximos bicos."); qc.invalidateQueries({ queryKey: ["admin"] }); },
  });

  function enviar(e: FormEvent) { e.preventDefault(); salvar.mutate(); }
  const exemplo = Math.round(10000 * tc / 100) + Math.round(10000 * tp / 100);

  return (
    <>
      <div className="cabeca">
        <h1>Categorias e taxas</h1>
        <p className="sub">Quanto a plataforma cobra e o preço de referência de cada tipo de bico.</p>
      </div>
      <form className="painel" style={{ marginBottom: 22 }} onSubmit={enviar}>
        <AvisoErro erro={salvar.error ?? taxa.error} />
        <div className="linha2" style={{ maxWidth: 560 }}>
          <label className="campo">Comissão do prestador (%)<input type="number" min={0} max={40} step={0.5} value={tp} onChange={(e) => setTp(Number(e.target.value))} /></label>
          <label className="campo">Taxa de serviço do contratante (%)<input type="number" min={0} max={20} step={0.5} value={tc} onChange={(e) => setTc(Number(e.target.value))} /></label>
        </div>
        <p className="sub" style={{ marginBottom: 14 }}>Num bico de R$ 100, a plataforma fica com {reais(exemplo)}. Bicos já publicados mantêm a taxa da época em que foram criados.</p>
        <button className="btn ceu" disabled={salvar.isPending}>Salvar taxas</button>
      </form>
      <div className="painel">
        <h2 style={{ marginBottom: 8 }}>Categorias</h2>
        <AvisoErro erro={cats.error} />
        <div className="rolagem">
          <table className="empilha">
            <thead><tr><th>Categoria</th><th>Grupo</th><th>Unidade</th><th className="n">Preço por unidade (R$)</th><th className="n">Mínimo (R$)</th><th className="n"><span className="sr">Ações</span></th></tr></thead>
            <tbody>{cats.data?.map((c) => <LinhaCategoria key={`${c.id}-${c.precoUnidadeCentavos}-${c.minimoCentavos}-${c.ativa}-${c.grupo}`} c={c} />)}</tbody>
          </table>
        </div>
        <datalist id="grupos-categoria">
          {[...new Set(cats.data?.map((c) => c.grupo).filter(Boolean))].map((g) => <option key={g} value={g} />)}
        </datalist>
      </div>
      <NovaCategoria grupos={[...new Set(cats.data?.map((c) => c.grupo ?? "").filter(Boolean))]} />
    </>
  );
}

/** Identificador a partir do nome: "Foto e vídeo" → "foto-e-video". O admin pode trocar antes de salvar. */
export function slug(t: string) {
  return t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 40);
}

function NovaCategoria({ grupos }: { grupos: string[] }) {
  const qc = useQueryClient();
  const toast = useToast();
  const [nome, setNome] = useState("");
  const [id, setId] = useState("");
  const [grupo, setGrupo] = useState("");
  const [exemplos, setExemplos] = useState("");
  const [preco, setPreco] = useState(40);
  const [minimo, setMinimo] = useState(40);
  const criar = useMutation({
    mutationFn: () => dados(api.POST("/api/v1/admin/categorias", {
      body: {
        id: id || slug(nome), nome: nome.trim(), unidade: "hora", precoUnidadeCentavos: Math.round(preco * 100),
        minimoCentavos: Math.round(minimo * 100), exemplos: exemplos.trim() || undefined, grupo: grupo.trim() || undefined,
      },
    })),
    onSuccess: (c) => {
      toast(`Categoria ${c.nome} criada.`);
      setNome(""); setId(""); setExemplos("");
      for (const k of [["admin", "categorias"], ["categorias"], ["profissoes"]]) qc.invalidateQueries({ queryKey: k });
    },
  });
  return (
    <form className="painel" style={{ marginTop: 22 }} onSubmit={(e) => { e.preventDefault(); criar.mutate(); }}>
      <h2 style={{ marginBottom: 6 }}>Nova categoria</h2>
      <p className="sub" style={{ marginBottom: 14 }}>A categoria define o preço por hora, o raio e o aviso de bico novo. Depois, ligue profissões a ela em Profissões.</p>
      <AvisoErro erro={criar.error} />
      <div className="linha2">
        <label className="campo">Nome<input required maxLength={60} value={nome} onChange={(e) => setNome(e.target.value)} placeholder="Ex.: Climatização" /></label>
        <label className="campo">Identificador<input maxLength={40} pattern="[a-z0-9-]{2,40}" value={id} placeholder={slug(nome) || "climatizacao"} onChange={(e) => setId(e.target.value)} />
          <span className="dica">Não muda depois. Deixe vazio para usar o sugerido.</span></label>
      </div>
      <div className="linha2">
        <label className="campo">Grupo<input required maxLength={60} list="grupos-nova" value={grupo} onChange={(e) => setGrupo(e.target.value)} placeholder="Ex.: Construção e manutenção" /></label>
        <label className="campo">Exemplos<input maxLength={160} value={exemplos} onChange={(e) => setExemplos(e.target.value)} placeholder="Ajuda quem publica a achar a categoria" /></label>
      </div>
      <datalist id="grupos-nova">{grupos.map((g) => <option key={g} value={g} />)}</datalist>
      <div className="linha2" style={{ maxWidth: 560 }}>
        <label className="campo">Preço por hora (R$)<input type="number" min={0} step={0.5} value={preco} onChange={(e) => setPreco(Number(e.target.value))} /></label>
        <label className="campo">Mínimo (R$)<input type="number" min={0} step={5} value={minimo} onChange={(e) => setMinimo(Number(e.target.value))} /></label>
      </div>
      <button className="btn ceu" disabled={criar.isPending || !nome.trim()}>Criar categoria</button>
    </form>
  );
}
