import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import type { Bico, TipoUsuario } from "@bikinho/api-client";
import { Link } from "react-router";
import { api, dados, urlArquivo } from "../api";
import { data, dataHora, km, MOTIVO_CONTESTACAO, plural, reais, ROTULO_STATUS, telefone } from "../formato";
import { ErroApi } from "@bikinho/api-client";
import { mensagemDeErro } from "./Erro";
import { PagamentoPix } from "./PagamentoPix";
import { IconeCategoria } from "./IconeCategoria";
import { useToast } from "./Toast";

type Acao = "aceitar" | "desistir" | "recusar_prestador" | "cancelar" | "pagar" | "concluir" | "confirmar" | "contestar"
  | "responder_contestacao";
type Corpo = { nota: number; comentario?: string } | { motivo: string; descricao: string } | { resposta: string };

const BOTAO: Record<Acao, { rotulo: string; classe: string; ok: string }> = {
  aceitar: { rotulo: "Quero fazer", classe: "bico", ok: "Bico reservado! Agora o contratante paga para confirmar." },
  pagar: { rotulo: "Pagar e confirmar", classe: "bico", ok: "Pagamento retido. O prestador já pode começar." },
  concluir: { rotulo: "Marcar concluído", classe: "azul", ok: "Enviado para o contratante confirmar." },
  confirmar: { rotulo: "Confirmar e avaliar", classe: "azul", ok: "Pagamento liberado. Obrigado pela avaliação!" },
  recusar_prestador: { rotulo: "Recusar prestador", classe: "contorno", ok: "Prestador liberado. O bico voltou a ficar aberto." },
  desistir: { rotulo: "Desistir", classe: "contorno", ok: "Você desistiu. O bico voltou a ficar aberto." },
  cancelar: { rotulo: "Cancelar", classe: "perigo", ok: "Bico cancelado." },
  contestar: { rotulo: "Contestar", classe: "perigo", ok: "Contestação enviada. O pagamento fica parado até o suporte decidir." },
  responder_contestacao: { rotulo: "Responder contestação", classe: "azul", ok: "Resposta enviada ao suporte." },
};

/** Ações que mexem com dinheiro já pago pedem confirmação antes. */
const PEDE_CONFIRMACAO: Partial<Record<Acao, string>> = {
  cancelar: "O Pix volta inteiro para você e o prestador é avisado. Cancelar?",
  desistir: "O contratante recebe o Pix de volta e o bico volta a ficar aberto. Desistir?",
};

async function executar(id: string, acao: Acao, corpo?: Corpo) {
  const p = { params: { path: { id } } };
  switch (acao) {
    case "aceitar": return dados(api.POST("/api/v1/bicos/{id}/aceitar", p));
    case "desistir": return dados(api.POST("/api/v1/bicos/{id}/desistir", p));
    case "recusar_prestador": return dados(api.POST("/api/v1/bicos/{id}/recusar-prestador", p));
    case "cancelar": return dados(api.POST("/api/v1/bicos/{id}/cancelar", p));
    case "pagar": return dados(api.POST("/api/v1/bicos/{id}/pagamento", p));
    case "concluir": return dados(api.POST("/api/v1/bicos/{id}/concluir", p));
    case "confirmar": return dados(api.POST("/api/v1/bicos/{id}/confirmar", { ...p, body: corpo as { nota: number } }));
    case "contestar":
      return dados(api.POST("/api/v1/bicos/{id}/contestar", { ...p, body: corpo as { motivo: "OUTRO"; descricao: string } }));
    case "responder_contestacao":
      return dados(api.POST("/api/v1/bicos/{id}/contestacao/resposta", { ...p, body: corpo as { resposta: string } }));
  }
}

/** Cartão de um bico. Os botões vêm de `acoes` da API; o portal não decide o que é permitido. */
export function BicoCard({ bico, perfil }: { bico: Bico; perfil: TipoUsuario }) {
  const qc = useQueryClient();
  const toast = useToast();
  const dlg = useRef<HTMLDialogElement>(null);
  const dlgContestar = useRef<HTMLDialogElement>(null);
  const dlgResposta = useRef<HTMLDialogElement>(null);
  const [nota, setNota] = useState(5);
  const [comentario, setComentario] = useState("");
  const [motivo, setMotivo] = useState(bico.status === "ACEITO" ? "NAO_COMPARECEU" : "SERVICO_INCOMPLETO");
  const [descricao, setDescricao] = useState("");
  const [resposta, setResposta] = useState("");
  const [pix, setPix] = useState(false);
  const [confirmando, setConfirmando] = useState<Acao | null>(null);

  const m = useMutation({
    mutationFn: (v: { acao: Acao; corpo?: Corpo }) => executar(bico.id!, v.acao, v.corpo),
    onSuccess: (r, v) => {
      // Pix: o pagamento nasce pendente; a confirmação chega pelo webhook enquanto o QR fica aberto
      if (v.acao === "pagar" && (r as { status?: string }).status === "PENDENTE") { setPix(true); return; }
      const pago = bico.status === "ACEITO";
      toast(pago && v.acao === "cancelar" ? "Bico cancelado. O Pix volta para você em instantes."
        : pago && v.acao === "desistir" ? "Você desistiu. O contratante recebe o dinheiro de volta."
          : BOTAO[v.acao].ok);
      setConfirmando(null);
      for (const d of [dlg, dlgContestar, dlgResposta]) d.current?.close();
      qc.invalidateQueries({ queryKey: ["bicos"] });
    },
    onError: (e, v) => {
      if (v.acao === "pagar" && e instanceof ErroApi && e.problema.codigo === "pagamento_em_andamento") { setPix(true); return; }
      setConfirmando(null);
      toast(mensagemDeErro(e));
    },
  });

  function clicar(a: Acao) {
    if (a === "confirmar") return dlg.current?.showModal();
    if (a === "contestar") return dlgContestar.current?.showModal();
    if (a === "responder_contestacao") return dlgResposta.current?.showModal();
    if (bico.status === "ACEITO" && PEDE_CONFIRMACAO[a]) return setConfirmando(a);
    m.mutate({ acao: a });
  }

  const acoes = (bico.acoes ?? []).filter((a): a is Acao => a in BOTAO);
  const s = bico.split;
  const [valor, legenda] =
    perfil === "PRESTADOR" ? [s?.prestadorRecebeCentavos, "você recebe"]
      : perfil === "FORNECEDOR" ? [s?.contratantePagaCentavos, "você paga, com taxa"]
        : [bico.valorCentavos, "valor do bico"];

  const qtd = Number(bico.quantidade ?? 0);
  const unidade = plural(bico.categoria?.unidade ?? "", qtd);
  const contato = perfil === "PRESTADOR" ? bico.fornecedor?.telefone : perfil === "FORNECEDOR" ? bico.prestador?.telefone : undefined;

  return (
    <article className="ticket">
      <div className="cab">
        <IconeCategoria id={bico.categoria?.id} />
        <div>
          <h3>{bico.titulo}</h3>
          <div className="cat">{bico.profissao?.nome ?? bico.categoria?.nome} · {String(qtd).replace(".", ",")} {unidade}</div>
        </div>
      </div>
      {bico.descricao && <p className="desc">{bico.descricao}</p>}
      <div className="meta">
        <span>{bico.bairro}{bico.distanciaKm != null && <> · <b>a {km(bico.distanciaKm)}</b></>}</span>
        <span>{data(bico.data)}</span>
        {bico.status && <span className={`status ${bico.status}`}>{ROTULO_STATUS[bico.status]}</span>}
      </div>
      {(bico.fornecedor || bico.prestador || bico.nota != null) && (
        <div className="meta fraca">
          {perfil !== "FORNECEDOR" && bico.fornecedor && <span>Por {bico.fornecedor.nome}</span>}
          {perfil !== "PRESTADOR" && bico.prestador && (
            <Link className="pessoa-link" to={`/prestadores/${bico.prestador.id}`}>
              <span className="avatar mini">{bico.prestador.foto ? <img src={urlArquivo(bico.prestador.foto)} alt="" /> : bico.prestador.nome?.[0]}</span>
              {bico.prestador.nome} <u>ver perfil</u>
            </Link>
          )}
          {bico.nota != null && <span>★ {bico.nota}/5</span>}
        </div>
      )}
      {bico.endereco && (bico.status === "ACEITO" || bico.status === "CONCLUIDO" || bico.status === "EM_CONTESTACAO") && (
        <div className="contato">
          <div><span>Endereço: </span><b>{bico.endereco}</b></div>
          {contato && <div><span>WhatsApp: </span><b>{telefone(contato)}</b></div>}
        </div>
      )}
      {perfil === "FORNECEDOR" && bico.prazoCancelamento && acoes.includes("cancelar") && (
        <p className="prazo">Cancelamento com Pix de volta até <b>{dataHora(bico.prazoCancelamento)}</b>.</p>
      )}
      {bico.prazoContestacao && (
        <p className="prazo">
          {perfil === "FORNECEDOR" ? "Confirme ou conteste" : "O contratante confirma ou contesta"} até <b>{dataHora(bico.prazoContestacao)}</b>.
          Depois disso o pagamento é liberado sozinho.
        </p>
      )}
      {bico.contestacao && (
        <div className="contestacao">
          <span className="quem">Contestação · {MOTIVO_CONTESTACAO[bico.contestacao.motivo ?? ""] ?? bico.contestacao.motivo}</span>
          <p>{bico.contestacao.descricao}</p>
          {bico.contestacao.resposta ? (
            <p className="resposta"><b>Resposta do prestador: </b>{bico.contestacao.resposta}</p>
          ) : perfil === "FORNECEDOR" && <p className="sub">Esperando a resposta do prestador.</p>}
          {bico.contestacao.decisao ? (
            <p className="decisao">
              {bico.contestacao.decisao === "LIBERADO" ? "O suporte liberou o pagamento ao prestador." : "O suporte devolveu o pagamento ao contratante."}
              {bico.contestacao.observacaoSuporte && <> {bico.contestacao.observacaoSuporte}</>}
            </p>
          ) : <p className="sub">O suporte do Bikinho analisa e decide. Até lá, o pagamento fica parado.</p>}
        </div>
      )}
      <div className="picote" />
      <div className="rodape">
        <div className="preco">{reais(valor)}<small>{legenda}</small></div>
        {confirmando ? (
          <div className="acoes confirma">
            <span>{PEDE_CONFIRMACAO[confirmando]}</span>
            <button type="button" className="btn perigo sm" disabled={m.isPending} onClick={() => m.mutate({ acao: confirmando })}>
              {m.isPending ? "Enviando…" : "Sim"}
            </button>
            <button type="button" className="btn contorno sm" disabled={m.isPending} onClick={() => setConfirmando(null)}>Não</button>
          </div>
        ) : acoes.length > 0 && (
          <div className="acoes">
            {acoes.map((a) => (
              <button key={a} type="button" className={`btn sm ${BOTAO[a].classe}`} disabled={m.isPending} onClick={() => clicar(a)}>
                {BOTAO[a].rotulo}
              </button>
            ))}
          </div>
        )}
      </div>

      {acoes.includes("pagar") && <PagamentoPix bicoId={bico.id!} aberto={pix} onFechar={() => setPix(false)} />}

      {acoes.includes("confirmar") && (
        <dialog ref={dlg} aria-labelledby={`conf-${bico.id}`}>
          <h2 id={`conf-${bico.id}`}>Confirmar serviço</h2>
          <p className="sub" style={{ marginTop: 4 }}>{bico.titulo} · {bico.prestador?.nome}</p>
          <div className="divisao">
            <div><span>Cobrado de você</span><b>{reais(s?.contratantePagaCentavos)}</b></div>
            <div><span>Repasse ao prestador</span><b>{reais(s?.prestadorRecebeCentavos)}</b></div>
          </div>
          <p style={{ margin: "18px 0 4px", fontWeight: 700 }}>Como foi o serviço?</p>
          <div className="estrelas" role="radiogroup" aria-label="Nota de 1 a 5">
            {[1, 2, 3, 4, 5].map((n) => (
              <button key={n} type="button" role="radio" aria-checked={nota === n} aria-label={`${n} de 5`}
                className={n <= nota ? "on" : ""} onClick={() => setNota(n)}>★</button>
            ))}
          </div>
          <label className="campo" style={{ marginTop: 12 }}>
            Comentário (opcional)
            <textarea maxLength={300} value={comentario} onChange={(e) => setComentario(e.target.value)} />
          </label>
          <div className="acoes">
            <button type="button" className="btn contorno" onClick={() => dlg.current?.close()}>Voltar</button>
            <button type="button" className="btn azul" disabled={m.isPending}
              onClick={() => m.mutate({ acao: "confirmar", corpo: { nota, comentario: comentario.trim() || undefined } })}>
              Confirmar e liberar pagamento
            </button>
          </div>
        </dialog>
      )}

      {acoes.includes("contestar") && (
        <dialog ref={dlgContestar} aria-labelledby={`cont-${bico.id}`}>
          <h2 id={`cont-${bico.id}`}>Contestar o bico</h2>
          <p className="sub" style={{ marginTop: 4 }}>
            O pagamento de {reais(s?.contratantePagaCentavos)} fica parado. O prestador pode responder, e o suporte decide se libera
            para ele ou devolve para você.
          </p>
          <div className="motivos" role="radiogroup" aria-label="Motivo">
            {(bico.status === "ACEITO" ? ["NAO_COMPARECEU", "OUTRO"] : ["SERVICO_INCOMPLETO", "SERVICO_MAL_FEITO", "OUTRO"]).map((k) => (
              <label key={k}>
                <input type="radio" name={`motivo-${bico.id}`} checked={motivo === k} onChange={() => setMotivo(k)} />
                {MOTIVO_CONTESTACAO[k]}
              </label>
            ))}
          </div>
          <label className="campo">
            O que aconteceu
            <textarea required maxLength={500} value={descricao} onChange={(e) => setDescricao(e.target.value)}
              placeholder="Conte com detalhes: o que foi combinado, o que foi feito, o que faltou." />
          </label>
          <div className="acoes">
            <button type="button" className="btn contorno" onClick={() => dlgContestar.current?.close()}>Voltar</button>
            <button type="button" className="btn bico" disabled={m.isPending || !descricao.trim()}
              onClick={() => m.mutate({ acao: "contestar", corpo: { motivo, descricao: descricao.trim() } })}>
              Enviar contestação
            </button>
          </div>
        </dialog>
      )}

      {acoes.includes("responder_contestacao") && (
        <dialog ref={dlgResposta} aria-labelledby={`resp-${bico.id}`}>
          <h2 id={`resp-${bico.id}`}>Responder à contestação</h2>
          <p className="sub" style={{ marginTop: 4 }}>
            O contratante disse: “{bico.contestacao?.descricao}”. Conte o seu lado; o suporte lê os dois antes de decidir.
            Você só pode responder uma vez.
          </p>
          <label className="campo" style={{ marginTop: 12 }}>
            Sua resposta
            <textarea required maxLength={500} value={resposta} onChange={(e) => setResposta(e.target.value)} />
          </label>
          <div className="acoes">
            <button type="button" className="btn contorno" onClick={() => dlgResposta.current?.close()}>Voltar</button>
            <button type="button" className="btn azul" disabled={m.isPending || !resposta.trim()}
              onClick={() => m.mutate({ acao: "responder_contestacao", corpo: { resposta: resposta.trim() } })}>
              Enviar resposta
            </button>
          </div>
        </dialog>
      )}
    </article>
  );
}
