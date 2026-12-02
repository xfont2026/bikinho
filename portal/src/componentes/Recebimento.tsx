import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect } from "react";
import { useSearchParams } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "./Erro";
import { useToast } from "./Toast";

const RETORNO: Record<string, string> = {
  ok: "Conta do Mercado Pago conectada. Agora você pode aceitar bicos.",
  cancelado: "Conexão cancelada no Mercado Pago.",
  erro: "Não foi possível conectar a conta. Tente de novo.",
  expirado: "O pedido de conexão expirou. Tente de novo.",
};

/** Onde o prestador recebe. Com Mercado Pago, ele conecta a própria conta (o dinheiro cai direto nela). */
export function Recebimento() {
  const qc = useQueryClient();
  const toast = useToast();
  const [params, setParams] = useSearchParams();
  const s = useQuery({ queryKey: ["recebimento"], queryFn: () => dados(api.GET("/api/v1/prestadores/me/recebimento")) });

  useEffect(() => {
    const r = params.get("recebimento");
    if (!r) return;
    toast(RETORNO[r] ?? RETORNO.erro);
    qc.invalidateQueries({ queryKey: ["recebimento"] });
    params.delete("recebimento");
    setParams(params, { replace: true });
  }, [params, setParams, toast, qc]);

  const conectar = useMutation({
    mutationFn: () => dados(api.POST("/api/v1/prestadores/me/recebimento/conectar", { params: { query: { destino: "portal" } } })),
    onSuccess: (r) => { if (r.url) window.location.href = r.url; },
  });
  const desconectar = useMutation({
    mutationFn: () => dados(api.DELETE("/api/v1/prestadores/me/recebimento")),
    onSuccess: () => { toast("Conta desconectada."); qc.invalidateQueries({ queryKey: ["recebimento"] }); },
  });

  if (!s.data?.exigido) return null;
  return (
    <div className="painel" style={{ marginBottom: 20 }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
        <div>
          <h2>Receber pagamentos</h2>
          <p className="sub" style={{ marginTop: 4 }}>
            {s.data.conectado
              ? `Conta do Mercado Pago conectada${s.data.conectadoEm ? ` em ${new Date(s.data.conectadoEm).toLocaleDateString("pt-BR")}` : ""}. O valor de cada bico cai direto nela.`
              : "Conecte sua conta do Mercado Pago para aceitar bicos. O valor de cada bico cai direto nela."}
          </p>
        </div>
        {s.data.conectado ? (
          <button type="button" className="btn contorno sm" disabled={desconectar.isPending} onClick={() => desconectar.mutate()}>Desconectar</button>
        ) : (
          <button type="button" className="btn bico" disabled={conectar.isPending} onClick={() => conectar.mutate()}>
            {conectar.isPending ? "Abrindo…" : "Conectar Mercado Pago"}
          </button>
        )}
      </div>
      <AvisoErro erro={conectar.error ?? desconectar.error} />
    </div>
  );
}
