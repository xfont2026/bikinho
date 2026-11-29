import { useQuery } from "@tanstack/react-query";
import type { StatusBico } from "@bikinho/api-client";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Carregando } from "../componentes/Estado";
import { reais, ROTULO_STATUS } from "../formato";

export function AdminPainel() {
  const q = useQuery({ queryKey: ["admin", "painel"], queryFn: () => dados(api.GET("/api/v1/admin/painel")) });
  if (q.isLoading) return <Carregando />;
  const p = q.data;
  const porStatus = Object.entries(p?.bicosPorStatus ?? {}) as Array<[StatusBico, number]>;
  const mx = Math.max(1, ...porStatus.map(([, n]) => n));
  const porCat = p?.bicosPorCategoria ?? [];
  const mc = Math.max(1, ...porCat.map((c) => c.bicos ?? 0));

  return (
    <>
      <div className="cabeca">
        <h1>Comissão recebida: {reais(p?.comissaoRealizadaCentavos)}</h1>
        <p className="sub">Mais {reais(p?.comissaoAReceberCentavos)} a receber em bicos com pagamento retido.</p>
      </div>
      <AvisoErro erro={q.error} />
      <div className="indicadores">
        <div className="indicador destaque"><div className="v">{reais(p?.comissaoRealizadaCentavos)}</div><div className="l">Comissão realizada</div></div>
        <div className="indicador"><div className="v">{reais(p?.volumeTransacionadoCentavos)}</div><div className="l">Volume transacionado</div></div>
        <div className="indicador"><div className="v">{p?.bicosPublicados ?? 0}</div><div className="l">Bicos publicados</div></div>
        <div className="indicador"><div className="v">{p?.prestadores ?? 0} / {p?.fornecedores ?? 0}</div><div className="l">Prestadores / contratantes</div></div>
      </div>
      <div className="duas">
        <div className="painel">
          <h2 style={{ marginBottom: 8 }}>Bicos por status</h2>
          <div className="barras">
            {porStatus.map(([s, n]) => (
              <div key={s}><span>{ROTULO_STATUS[s] ?? s}</span><i style={{ width: `${(n / mx) * 100}%` }} /><em>{n}</em></div>
            ))}
          </div>
        </div>
        <div className="painel">
          <h2 style={{ marginBottom: 8 }}>Por categoria</h2>
          {porCat.length ? (
            <div className="barras">
              {porCat.map((c) => (
                <div key={c.categoriaId}><span>{c.nome}</span><i style={{ width: `${((c.bicos ?? 0) / mc) * 100}%`, background: "var(--destaque)" }} /><em>{c.bicos}</em></div>
              ))}
            </div>
          ) : <p className="sub">Nenhum bico publicado ainda.</p>}
        </div>
      </div>
    </>
  );
}
