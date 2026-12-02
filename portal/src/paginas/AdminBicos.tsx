import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { StatusBico } from "@bikinho/api-client";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Carregando } from "../componentes/Estado";
import { useToast } from "../componentes/Toast";
import { reais, ROTULO_STATUS, telefone } from "../formato";

type Filtro = "andamento" | "todos";

const PAGAMENTO: Record<string, string> = {
  PENDENTE: "Pix gerado", RETIDO: "Pago (retido)", LIBERADO: "Liberado", ESTORNADO: "Estornado", FALHOU: "Falhou",
};

const PODE_CANCELAR = new Set(["ABERTO", "AGUARDANDO_PAGAMENTO", "ACEITO", "CONCLUIDO"]);

export function AdminBicos() {
  const qc = useQueryClient();
  const toast = useToast();
  const [filtro, setFiltro] = useState<Filtro>("andamento");
  const [confirmando, setConfirmando] = useState<string | null>(null);

  const q = useQuery({
    queryKey: ["admin", "bicos", filtro],
    queryFn: () => dados(api.GET("/api/v1/admin/bicos", { params: { query: { filtro } } })),
  });
  const cancelar = useMutation({
    mutationFn: (id: string) => dados(api.POST("/api/v1/admin/bicos/{id}/cancelar", { params: { path: { id } } })),
    onSuccess: (_r, id) => {
      const b = q.data?.find((x) => x.id === id);
      toast(b?.pagamento === "RETIDO" ? `Bico cancelado e ${reais(b.pagaCentavos)} estornados ao contratante.` : "Bico cancelado.");
      setConfirmando(null);
      qc.invalidateQueries({ queryKey: ["admin"] });
    },
    onError: () => setConfirmando(null),
  });
  const l = q.data ?? [];

  return (
    <>
      <div className="cabeca">
        <h1>Bicos</h1>
        <p className="sub">Cancelar um bico já pago devolve o Pix inteiro ao contratante.</p>
      </div>
      <div className="segmentos" role="group" aria-label="Filtro">
        <button type="button" className={`btn sm ${filtro === "andamento" ? "ceu" : "contorno"}`} aria-pressed={filtro === "andamento"}
          onClick={() => setFiltro("andamento")}>Em andamento</button>
        <button type="button" className={`btn sm ${filtro === "todos" ? "ceu" : "contorno"}`} aria-pressed={filtro === "todos"}
          onClick={() => setFiltro("todos")}>Todos</button>
      </div>
      <AvisoErro erro={q.error ?? cancelar.error} />
      {q.isLoading ? <Carregando /> : l.length === 0 ? (
        <div className="vazio">Nenhum bico {filtro === "andamento" ? "em andamento" : "publicado"}.</div>
      ) : (
        <div className="painel rolagem">
          <table className="empilha">
            <thead><tr><th>Bico</th><th>Situação</th><th>Contratante</th><th>Prestador</th><th className="n">Pix</th><th>Pagamento</th><th className="n"><span className="sr">Ações</span></th></tr></thead>
            <tbody>
              {l.map((b) => {
                const retido = b.pagamento === "RETIDO";
                return (
                  <tr key={b.id}>
                    <td data-l="Bico"><b>{b.titulo}</b><br /><span className="sub">{b.criadoEm ? new Date(b.criadoEm).toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }) : ""}</span></td>
                    <td data-l="Situação"><span className={`status ${b.status}`}>{ROTULO_STATUS[b.status as StatusBico] ?? b.status}</span></td>
                    <td data-l="Contratante">{b.contratante ?? "—"}<br /><span className="sub" style={{ whiteSpace: "nowrap" }}>{telefone(b.contratanteTelefone)}</span></td>
                    <td data-l="Prestador">{b.prestador ?? "—"}</td>
                    <td data-l="Pix" className="n">{reais(b.pagaCentavos)}</td>
                    <td data-l="Pagamento">{b.pagamento ? PAGAMENTO[b.pagamento] ?? b.pagamento : "—"}</td>
                    <td data-l="" className="n">
                      {!PODE_CANCELAR.has(b.status ?? "") ? null : confirmando === b.id ? (
                        <span className="confirma">
                          <span>{retido ? `Estornar ${reais(b.pagaCentavos)}?` : "Cancelar?"}</span>
                          <button type="button" className="btn perigo sm" disabled={cancelar.isPending}
                            onClick={() => cancelar.mutate(b.id!)}>{cancelar.isPending ? "Cancelando…" : "Sim"}</button>
                          <button type="button" className="btn contorno sm" disabled={cancelar.isPending} onClick={() => setConfirmando(null)}>Não</button>
                        </span>
                      ) : (
                        <button type="button" className="btn perigo sm" onClick={() => setConfirmando(b.id!)}>
                          {retido ? "Cancelar e estornar" : "Cancelar"}
                        </button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
