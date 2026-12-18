import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { CampoLocalizacao, useLocalizacao } from "../componentes/Localizacao";
import { AvisoErro } from "../componentes/Erro";
import { useToast } from "../componentes/Toast";
import { hojeMais, reais } from "../formato";
import { useProfissoes } from "../componentes/Profissoes";

/** Valor do select para quem não achou a profissão: aí escolhe a categoria, como antes. */
const OUTRO = "__outro";

function useAtrasado<T>(valor: T, ms = 300) {
  const [v, setV] = useState(valor);
  useEffect(() => { const t = setTimeout(() => setV(valor), ms); return () => clearTimeout(t); }, [valor, ms]);
  return v;
}

export function Publicar() {
  const navegar = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const categorias = useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")) });

  const grupos = useProfissoes();
  const [profissao, setProfissao] = useState("");
  const [categoriaId, setCategoriaId] = useState("");
  const [titulo, setTitulo] = useState("");
  const [quantidade, setQuantidade] = useState("2");
  const [dataDesejada, setData] = useState(hojeMais(3));
  const [descricao, setDescricao] = useState("");
  const [endereco, setEndereco] = useState("");
  // CEP preenche rua (o número fica com a pessoa), bairro, cidade e o ponto no mapa
  const loc = useLocalizacao((rua) => setEndereco((e) => (e.trim() ? e : `${rua}, `)));
  const [ajuste, setAjuste] = useState(0);
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);

  const escolhida = profissao && profissao !== OUTRO
    ? grupos.data?.flatMap((g) => g.profissoes ?? []).find((p) => p.id === profissao) : undefined;
  // com profissão, a categoria (preço) vem dela; em "Outro", a pessoa escolhe a categoria
  const cat = escolhida
    ? categorias.data?.find((c) => c.id === escolhida.categoriaId)
    : profissao === OUTRO ? (categorias.data?.find((c) => c.id === categoriaId) ?? categorias.data?.[0]) : undefined;
  const q = useAtrasado(Number(quantidade.replace(",", ".")) || 0);
  const est = useQuery({
    queryKey: ["estimativa", cat?.id, q, ajuste],
    queryFn: () => dados(api.POST("/api/v1/estimativas", { body: { categoriaId: cat!.id!, quantidade: q, ajustePct: ajuste } })),
    enabled: !!cat && q > 0,
    placeholderData: keepPreviousData,
  });

  async function publicar(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    const { ponto, bairro, cidade, cep } = loc.local;
    if (!ponto || !cidade) {
      toast("Informe o CEP do serviço ou use sua localização, para os prestadores perto verem o bico.");
      return;
    }
    setEnviando(true);
    const [lat, lng] = ponto;
    try {
      const b = await dados(api.POST("/api/v1/bicos", {
        body: {
          categoriaId: cat!.id!, profissaoId: escolhida?.id, titulo, descricao: descricao.trim() || undefined, quantidade: q, ajustePct: ajuste,
          data: dataDesejada, lat, lng, bairro: bairro.trim(), cidade, endereco, cep: cep.length === 8 ? cep : undefined,
        },
      }));
      const m = await dados(api.GET("/api/v1/bicos/{id}/prestadores-no-raio", { params: { path: { id: b.id! } } })).catch(() => null);
      qc.invalidateQueries({ queryKey: ["bicos"] });
      toast(m?.total ? `Piu! Bico publicado. ${m.total} prestador${m.total > 1 ? "es atendem" : " atende"} esse bairro.`
        : "Bico publicado. Ainda não há prestador nesse raio; ele aparece assim que alguém ampliar o raio.");
      navegar("/meus-bicos");
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  const s = est.data?.split;
  return (
    <>
      <div className="cabeca">
        <h1>Publicar um bico</h1>
        <p className="sub">Escolha o profissional e descreva o serviço. O valor é estimado pelo tipo de serviço e pelo tempo; você pode ajustar até 30%.</p>
      </div>
      <div className="duas">
        <form className="painel" onSubmit={publicar}>
          <AvisoErro erro={erro ?? categorias.error ?? grupos.error} />
          <label className="campo">
            Quem você procura
            <select value={profissao} onChange={(e) => setProfissao(e.target.value)} required>
              <option value="" disabled>Escolha o profissional</option>
              {grupos.data?.map((g) => (
                <optgroup key={g.nome} label={g.nome}>
                  {g.profissoes?.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
                </optgroup>
              ))}
              <optgroup label="Não achou?">
                <option value={OUTRO}>Outro tipo de serviço</option>
              </optgroup>
            </select>
            {escolhida && cat && <span className="dica">Categoria: {cat.nome}. O aviso vai para quem faz esse tipo de serviço perto.</span>}
          </label>
          {profissao === OUTRO && (
            <label className="campo">
              Tipo de serviço
              <select value={cat?.id ?? ""} onChange={(e) => setCategoriaId(e.target.value)} required>
                {categorias.data?.map((c) => <option key={c.id} value={c.id}>{c.nome}</option>)}
              </select>
              {cat?.exemplos && <span className="dica">{cat.exemplos}</span>}
            </label>
          )}
          <label className="campo">
            Título
            <input required maxLength={80} placeholder="Ex.: Consertar a torneira da cozinha" value={titulo} onChange={(e) => setTitulo(e.target.value)} />
          </label>
          <div className="linha2">
            <label className="campo">
              {/* sem tipo escolhido ainda, vale "hora": todas as categorias são por hora */}
              {(cat?.unidade ?? "hora") === "hora" ? "Quantas horas, mais ou menos" : `Quantidade (${cat?.unidade})`}
              <input type="number" min={cat?.unidade === "hora" ? "0.5" : "0.01"} step={cat?.unidade === "hora" ? "0.5" : "any"} required
                value={quantidade} onChange={(e) => setQuantidade(e.target.value)} />
              {cat?.unidade === "hora" && <span className="dica">O tempo que alguém com prática levaria.</span>}
            </label>
            <label className="campo">
              Data desejada
              <input type="date" min={hojeMais(0)} required value={dataDesejada} onChange={(e) => setData(e.target.value)} />
            </label>
          </div>
          <label className="campo">
            Descrição
            <textarea maxLength={300} placeholder="O que precisa ser feito, o que já está disponível no local…" value={descricao} onChange={(e) => setDescricao(e.target.value)} />
          </label>
          <CampoLocalizacao loc={loc} rotuloBairro="Bairro do serviço" cepObrigatorio />
          <label className="campo">
            Endereço completo
            <input required maxLength={160} placeholder="Rua, número, complemento" value={endereco} onChange={(e) => setEndereco(e.target.value)} />
            <span className="dica">Só aparece para o prestador depois que você paga. Antes ele vê o bairro e a distância.</span>
          </label>
          <label className="campo">
            Ajuste no valor: {ajuste > 0 ? "+" : ""}{ajuste}%
            <input type="range" min={-30} max={30} step={5} value={ajuste} onChange={(e) => setAjuste(Number(e.target.value))} />
          </label>
          <button className="btn bico largo" disabled={enviando || loc.buscando || !cat || !est.data}>{enviando ? "Publicando…" : "Publicar bico"}</button>
        </form>

        <aside className="estimativa" aria-live="polite">
          <div className="rotulo">Valor estimado do bico</div>
          <div className="grande">{reais(est.data?.valorCentavos)}</div>
          <div className="base">
            {cat && <>{reais(cat.precoUnidadeCentavos)} por {cat.unidade} · mínimo {reais(cat.minimoCentavos)}</>}
            {ajuste !== 0 && est.data && <> · base {reais(est.data.baseCentavos)}</>}
          </div>
          <div className="divisao">
            <div><span>Você paga (taxa de {est.data?.taxaContratantePct ?? "—"}%)</span><b>{reais(s?.contratantePagaCentavos)}</b></div>
            <div><span>Prestador recebe</span><b>{reais(s?.prestadorRecebeCentavos)}</b></div>
          </div>
          <p className="garantia">O pagamento fica guardado e só vai para o prestador depois que você confirma o serviço.</p>
        </aside>
      </div>
    </>
  );
}
