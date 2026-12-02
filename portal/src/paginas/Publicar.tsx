import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { BAIRROS, bairroMaisProximo, NOMES_BAIRROS } from "../bairros";
import { AvisoErro } from "../componentes/Erro";
import { useToast } from "../componentes/Toast";
import { hojeMais, reais } from "../formato";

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

  const [categoriaId, setCategoriaId] = useState("");
  const [titulo, setTitulo] = useState("");
  const [quantidade, setQuantidade] = useState("2");
  const [dataDesejada, setData] = useState(hojeMais(3));
  const [descricao, setDescricao] = useState("");
  const [bairro, setBairro] = useState("Vila Mariana");
  const [ponto, setPonto] = useState<[number, number] | null>(null); // GPS do navegador, se usado
  const [endereco, setEndereco] = useState("");
  const [cep, setCep] = useState("");
  const [ajuste, setAjuste] = useState(0);
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);

  const cat = categorias.data?.find((c) => c.id === categoriaId) ?? categorias.data?.[0];
  const q = useAtrasado(Number(quantidade.replace(",", ".")) || 0);
  const est = useQuery({
    queryKey: ["estimativa", cat?.id, q, ajuste],
    queryFn: () => dados(api.POST("/api/v1/estimativas", { body: { categoriaId: cat!.id!, quantidade: q, ajustePct: ajuste } })),
    enabled: !!cat && q > 0,
    placeholderData: keepPreviousData,
  });

  function usarLocalizacao() {
    navigator.geolocation?.getCurrentPosition(
      (p) => { setPonto([p.coords.latitude, p.coords.longitude]); setBairro(bairroMaisProximo(p.coords.latitude, p.coords.longitude)); },
      () => toast("Não foi possível pegar sua localização. Escolha o bairro."),
    );
  }

  async function publicar(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    setEnviando(true);
    const [lat, lng] = ponto ?? BAIRROS[bairro];
    try {
      const b = await dados(api.POST("/api/v1/bicos", {
        body: {
          categoriaId: cat!.id!, titulo, descricao: descricao.trim() || undefined, quantidade: q, ajustePct: ajuste,
          data: dataDesejada, lat, lng, bairro, cidade: "São Paulo", endereco, cep: cep.replace(/\D/g, "") || undefined,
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
        <p className="sub">Descreva um serviço simples. O valor é estimado pela categoria e pela quantidade; você pode ajustar até 30%.</p>
      </div>
      <div className="duas">
        <form className="painel" onSubmit={publicar}>
          <AvisoErro erro={erro ?? categorias.error} />
          <label className="campo">
            Categoria
            <select value={cat?.id ?? ""} onChange={(e) => setCategoriaId(e.target.value)} required>
              {categorias.data?.map((c) => <option key={c.id} value={c.id}>{c.nome}</option>)}
            </select>
            {cat?.exemplos && <span className="dica">{cat.exemplos}</span>}
          </label>
          <label className="campo">
            Título
            <input required maxLength={80} placeholder="Ex.: Consertar a torneira da cozinha" value={titulo} onChange={(e) => setTitulo(e.target.value)} />
          </label>
          <div className="linha2">
            <label className="campo">
              {cat?.unidade === "hora" ? "Quantas horas, mais ou menos" : `Quantidade (${cat?.unidade ?? ""})`}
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
          <div className="linha2">
            <label className="campo">
              Bairro do serviço
              <select value={bairro} onChange={(e) => { setBairro(e.target.value); setPonto(null); }}>
                {NOMES_BAIRROS.map((n) => <option key={n}>{n}</option>)}
              </select>
              <button type="button" className="link-btn" style={{ alignSelf: "flex-start" }} onClick={usarLocalizacao}>
                {ponto ? "Usando sua localização" : "Usar minha localização"}
              </button>
            </label>
            <label className="campo">
              <span className="rotulo">CEP <span className="dica">opcional</span></span>
              <input inputMode="numeric" maxLength={9} placeholder="04010-000" value={cep} onChange={(e) => setCep(e.target.value)} />
            </label>
          </div>
          <label className="campo">
            Endereço completo
            <input required maxLength={160} placeholder="Rua, número, complemento" value={endereco} onChange={(e) => setEndereco(e.target.value)} />
            <span className="dica">Só aparece para o prestador depois que você paga. Antes ele vê o bairro e a distância.</span>
          </label>
          <label className="campo">
            Ajuste no valor: {ajuste > 0 ? "+" : ""}{ajuste}%
            <input type="range" min={-30} max={30} step={5} value={ajuste} onChange={(e) => setAjuste(Number(e.target.value))} />
          </label>
          <button className="btn bico largo" disabled={enviando || !cat || !est.data}>{enviando ? "Publicando…" : "Publicar bico"}</button>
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
