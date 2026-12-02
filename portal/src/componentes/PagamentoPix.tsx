import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { api, dados } from "../api";
import { reais } from "../formato";
import { useToast } from "./Toast";

/**
 * Pix do contratante: QR Code e copia-e-cola. Enquanto aberto, consulta o pagamento a cada 3 s; quando o
 * Mercado Pago confirma (webhook → RETIDO), fecha sozinho e atualiza a lista.
 */
export function PagamentoPix({ bicoId, aberto, onFechar }: { bicoId: string; aberto: boolean; onFechar: () => void }) {
  const dlg = useRef<HTMLDialogElement>(null);
  const qc = useQueryClient();
  const toast = useToast();
  const [copiado, setCopiado] = useState(false);
  const [gerando, setGerando] = useState(false);

  const q = useQuery({
    queryKey: ["pagamento", bicoId],
    queryFn: () => dados(api.GET("/api/v1/bicos/{id}/pagamento", { params: { path: { id: bicoId } } })),
    enabled: aberto,
    refetchInterval: (c) => (c.state.data?.status === "PENDENTE" ? 3000 : false),
  });
  const p = q.data;

  useEffect(() => {
    if (aberto && !dlg.current?.open) dlg.current?.showModal();
    if (!aberto && dlg.current?.open) dlg.current.close();
  }, [aberto]);

  useEffect(() => {
    if (aberto && p?.status === "RETIDO") {
      toast("Pagamento confirmado. O prestador já pode começar.");
      qc.invalidateQueries({ queryKey: ["bicos"] });
      onFechar();
    }
  }, [aberto, p?.status, qc, toast, onFechar]);

  async function copiar() {
    if (!p?.pixCopiaECola) return;
    await navigator.clipboard?.writeText(p.pixCopiaECola);
    setCopiado(true);
    setTimeout(() => setCopiado(false), 2000);
  }

  async function gerarNovo() {
    setGerando(true);
    try {
      await dados(api.POST("/api/v1/bicos/{id}/pagamento", { params: { path: { id: bicoId } } }));
      await q.refetch();
    } catch (e) {
      toast(e instanceof Error ? e.message : "Não foi possível gerar o Pix.");
    } finally {
      setGerando(false);
    }
  }

  const venceu = p?.status === "FALHOU" || (p?.pixExpiraEm != null && new Date(p.pixExpiraEm) < new Date());
  const vence = p?.pixExpiraEm ? new Date(p.pixExpiraEm).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" }) : null;

  return (
    <dialog ref={dlg} onClose={onFechar} aria-labelledby={`pix-${bicoId}`}>
      <h2 id={`pix-${bicoId}`}>Pagar com Pix</h2>
      {!p ? <p className="sub" style={{ marginTop: 8 }}>Carregando…</p> : venceu ? (
        <>
          <p className="sub" style={{ marginTop: 8 }}>Esse Pix venceu sem pagamento. Gere um novo para continuar.</p>
          <div className="acoes">
            <button type="button" className="btn contorno" onClick={onFechar}>Fechar</button>
            <button type="button" className="btn bico" disabled={gerando} onClick={gerarNovo}>{gerando ? "Gerando…" : "Gerar novo Pix"}</button>
          </div>
        </>
      ) : (
        <>
          <p className="sub" style={{ marginTop: 4 }}>
            {reais(p.valorTotalCentavos)}{vence && <> · vence às {vence}</>}. Abra o app do seu banco e leia o código.
          </p>
          <div className="pix">
            {p.pixQrBase64 && <img src={`data:image/png;base64,${p.pixQrBase64}`} alt="QR Code do Pix" width={220} height={220} />}
            <label className="campo" style={{ width: "100%", marginBottom: 0 }}>
              Pix copia e cola
              <textarea readOnly value={p.pixCopiaECola ?? ""} rows={3} onFocus={(e) => e.currentTarget.select()} />
            </label>
            <button type="button" className="btn bico largo" onClick={copiar}>{copiado ? "Copiado!" : "Copiar código"}</button>
          </div>
          <p className="aguardando" role="status"><span aria-hidden="true" /> Aguardando o pagamento…</p>
          <div className="acoes">
            <button type="button" className="btn contorno" onClick={onFechar}>Pagar depois</button>
          </div>
        </>
      )}
    </dialog>
  );
}
