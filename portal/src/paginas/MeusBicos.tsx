import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { api, dados } from "../api";
import { BicoCard } from "../componentes/BicoCard";
import { AvisoErro } from "../componentes/Erro";
import { Carregando, Vazio } from "../componentes/Estado";
import { reais } from "../formato";

const PRIORIDADE = ["CONCLUIDO", "EM_CONTESTACAO", "AGUARDANDO_PAGAMENTO", "ACEITO", "ABERTO", "PAGO", "CANCELADO"];

export function MeusBicos() {
  const q = useQuery({
    queryKey: ["bicos", "meus"],
    queryFn: () => dados(api.GET("/api/v1/bicos/meus", { params: { query: { limite: 100 } } })),
  });
  const l = [...(q.data?.itens ?? [])].sort((a, b) => PRIORIDADE.indexOf(a.status!) - PRIORIDADE.indexOf(b.status!));
  const n = (s: string) => l.filter((b) => b.status === s).length;
  const pago = l.filter((b) => b.status === "PAGO").reduce((t, b) => t + (b.split?.contratantePagaCentavos ?? 0), 0);

  return (
    <>
      <div className="cabeca">
        <h1>Meus bicos</h1>
        <p className="sub">Quando um prestador aceitar, pague para confirmar. Depois do serviço, confirme para liberar o pagamento.</p>
      </div>
      <div className="indicadores">
        <div className="indicador"><div className="v">{n("ABERTO")}</div><div className="l">Abertos</div></div>
        <div className={`indicador${n("AGUARDANDO_PAGAMENTO") + n("CONCLUIDO") ? " destaque" : ""}`}><div className="v">{n("AGUARDANDO_PAGAMENTO") + n("CONCLUIDO")}</div><div className="l">Esperando você</div></div>
        <div className="indicador"><div className="v">{n("ACEITO")}</div><div className="l">Em andamento</div></div>
        <div className="indicador"><div className="v">{reais(pago)}</div><div className="l">Total pago</div></div>
      </div>
      <AvisoErro erro={q.error} />
      {q.isLoading ? <Carregando /> : l.length ? (
        <div className="grade">{l.map((b) => <BicoCard key={b.id} bico={b} perfil="FORNECEDOR" />)}</div>
      ) : (
        <Vazio acao={<Link className="btn bico" to="/publicar">Publicar o primeiro bico</Link>}>Nenhum bico publicado ainda.</Vazio>
      )}
    </>
  );
}
