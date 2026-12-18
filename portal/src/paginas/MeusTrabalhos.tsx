import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { api, dados } from "../api";
import { BicoCard } from "../componentes/BicoCard";
import { AvisoErro } from "../componentes/Erro";
import { Carregando, Vazio } from "../componentes/Estado";
import { reais } from "../formato";
import { usePerfilPrestador } from "./usePrestador";

const PRIORIDADE = ["EM_CONTESTACAO", "ACEITO", "AGUARDANDO_PAGAMENTO", "CONCLUIDO", "PAGO", "ABERTO", "CANCELADO"];

export function MeusTrabalhos() {
  const perfil = usePerfilPrestador();
  const q = useQuery({
    queryKey: ["bicos", "meus"],
    queryFn: () => dados(api.GET("/api/v1/bicos/meus", { params: { query: { limite: 100 } } })),
  });
  const l = [...(q.data?.itens ?? [])].sort((a, b) => PRIORIDADE.indexOf(a.status!) - PRIORIDADE.indexOf(b.status!));
  const recebido = l.filter((b) => b.status === "PAGO").reduce((t, b) => t + (b.split?.prestadorRecebeCentavos ?? 0), 0);
  const rep = perfil.data?.reputacao;

  return (
    <>
      <div className="cabeca">
        <h1>Meus trabalhos</h1>
        <p className="sub">O que você aceitou, o que está fazendo e quanto já entrou no bolso.</p>
      </div>
      <div className="indicadores">
        <div className="indicador destaque"><div className="v">{reais(recebido)}</div><div className="l">Recebido</div></div>
        <div className="indicador"><div className="v">{l.filter((b) => b.status === "ACEITO").length}</div><div className="l">Para fazer</div></div>
        <div className="indicador"><div className="v">{l.filter((b) => b.status === "AGUARDANDO_PAGAMENTO").length}</div><div className="l">Aguardando pagamento</div></div>
        <div className="indicador"><div className="v">{rep?.media != null ? `${String(rep.media).replace(".", ",")} ★` : "—"}</div><div className="l">Sua avaliação ({rep?.avaliacoes ?? 0})</div></div>
      </div>
      <AvisoErro erro={q.error} />
      {q.isLoading ? <Carregando /> : l.length ? (
        <div className="grade">{l.map((b) => <BicoCard key={b.id} bico={b} perfil="PRESTADOR" />)}</div>
      ) : (
        <Vazio acao={<Link className="btn bico" to="/bicos">Ver bicos perto</Link>}>Você ainda não pegou nenhum bico.</Vazio>
      )}
    </>
  );
}
