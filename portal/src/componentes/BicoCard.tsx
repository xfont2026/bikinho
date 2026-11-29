import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import type { Bico, TipoUsuario } from "@bikinho/api-client";
import { api, dados } from "../api";
import { data, km, plural, reais, ROTULO_STATUS, telefone } from "../formato";
import { mensagemDeErro } from "./Erro";
import { useToast } from "./Toast";

type Acao = "aceitar" | "desistir" | "recusar_prestador" | "cancelar" | "pagar" | "concluir" | "confirmar";

const BOTAO: Record<Acao, { rotulo: string; classe: string; ok: string }> = {
  aceitar: { rotulo: "Quero fazer", classe: "bico", ok: "Bico reservado! Agora o contratante paga para confirmar." },
  pagar: { rotulo: "Pagar e confirmar", classe: "bico", ok: "Pagamento retido. O prestador já pode começar." },
  concluir: { rotulo: "Marcar concluído", classe: "", ok: "Enviado para o contratante confirmar." },
  confirmar: { rotulo: "Confirmar e avaliar", classe: "bico", ok: "Pagamento liberado. Obrigado pela avaliação!" },
  recusar_prestador: { rotulo: "Recusar prestador", classe: "contorno", ok: "Prestador liberado. O bico voltou a ficar aberto." },
  desistir: { rotulo: "Desistir", classe: "contorno", ok: "Você desistiu. O bico voltou a ficar aberto." },
  cancelar: { rotulo: "Cancelar", classe: "perigo", ok: "Bico cancelado." },
};

async function executar(id: string, acao: Acao, corpo?: { nota: number; comentario?: string }) {
  const p = { params: { path: { id } } };
  switch (acao) {
    case "aceitar": return dados(api.POST("/api/v1/bicos/{id}/aceitar", p));
    case "desistir": return dados(api.POST("/api/v1/bicos/{id}/desistir", p));
    case "recusar_prestador": return dados(api.POST("/api/v1/bicos/{id}/recusar-prestador", p));
    case "cancelar": return dados(api.POST("/api/v1/bicos/{id}/cancelar", p));
    case "pagar": return dados(api.POST("/api/v1/bicos/{id}/pagamento", p));
    case "concluir": return dados(api.POST("/api/v1/bicos/{id}/concluir", p));
    case "confirmar": return dados(api.POST("/api/v1/bicos/{id}/confirmar", { ...p, body: corpo! }));
  }
}

/** Cartão de um bico. Os botões vêm de `acoes` da API; o portal não decide o que é permitido. */
export function BicoCard({ bico, perfil }: { bico: Bico; perfil: TipoUsuario }) {
  const qc = useQueryClient();
  const toast = useToast();
  const dlg = useRef<HTMLDialogElement>(null);
  const [nota, setNota] = useState(5);
  const [comentario, setComentario] = useState("");

  const m = useMutation({
    mutationFn: (v: { acao: Acao; corpo?: { nota: number; comentario?: string } }) => executar(bico.id!, v.acao, v.corpo),
    onSuccess: (_r, v) => { toast(BOTAO[v.acao].ok); dlg.current?.close(); qc.invalidateQueries({ queryKey: ["bicos"] }); },
    onError: (e) => toast(mensagemDeErro(e)),
  });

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
    <article className="bico-linha">
      <div className="info">
        <div className="titulo">
          <h3>{bico.titulo}</h3>
          {bico.status && <span className={`status ${bico.status}`}>{ROTULO_STATUS[bico.status]}</span>}
        </div>
        <div className="meta">
          <span>{bico.categoria?.nome}, {String(qtd).replace(".", ",")} {unidade}</span>
          <span>{bico.bairro}{bico.distanciaKm != null && <>, <b>a {km(bico.distanciaKm)}</b></>}</span>
          <span>para {data(bico.data)}</span>
          {perfil !== "FORNECEDOR" && bico.fornecedor && <span>{bico.fornecedor.nome}</span>}
          {perfil !== "PRESTADOR" && bico.prestador && <span>com {bico.prestador.nome}</span>}
          {bico.nota != null && <span>nota {bico.nota}/5</span>}
        </div>
        {bico.descricao && <p className="desc">{bico.descricao}</p>}
      </div>
      <div className="lado">
        <div className="preco">{reais(valor)}<small>{legenda}</small></div>
        {acoes.length > 0 && (
          <div className="acoes">
            {acoes.map((a) => (
              <button key={a} type="button" className={`btn sm ${BOTAO[a].classe}`} disabled={m.isPending}
                onClick={() => (a === "confirmar" ? dlg.current?.showModal() : m.mutate({ acao: a }))}>
                {BOTAO[a].rotulo}
              </button>
            ))}
          </div>
        )}
      </div>
      {bico.endereco && (bico.status === "ACEITO" || bico.status === "CONCLUIDO") && (
        <div className="contato">
          <div><span>Endereço </span><b>{bico.endereco}</b></div>
          {contato && <div><span>WhatsApp </span><b>{telefone(contato)}</b></div>}
        </div>
      )}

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
            <button type="button" className="btn bico" disabled={m.isPending}
              onClick={() => m.mutate({ acao: "confirmar", corpo: { nota, comentario: comentario.trim() || undefined } })}>
              Confirmar e liberar pagamento
            </button>
          </div>
        </dialog>
      )}
    </article>
  );
}
