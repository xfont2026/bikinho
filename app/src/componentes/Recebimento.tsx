import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import * as WebBrowser from "expo-web-browser";
import { View } from "react-native";
import { api, dados } from "@/api";
import { cor } from "@/tema";
import { useToast } from "./Toast";
import { Aviso, Botao, Cartao, Pilula, T } from "./ui";

const RETORNO: Record<string, string> = {
  ok: "Conta do Mercado Pago conectada. Agora você pode aceitar bicos.",
  cancelado: "Conexão cancelada.",
  erro: "Não foi possível conectar a conta. Tente de novo.",
  expirado: "O pedido de conexão expirou. Tente de novo.",
};

export function useRecebimento() {
  return useQuery({ queryKey: ["recebimento"], queryFn: () => dados(api.GET("/api/v1/prestadores/me/recebimento")) });
}

/**
 * Conta onde o prestador recebe. Abre o Mercado Pago numa sessão de navegador; depois de autorizar, a API redireciona
 * para bikinho://perfil?recebimento=ok, o que fecha a sessão e devolve o resultado aqui.
 */
export function Recebimento() {
  const qc = useQueryClient();
  const toast = useToast();
  const s = useRecebimento();

  const conectar = useMutation({
    mutationFn: async () => {
      const { url } = await dados(api.POST("/api/v1/prestadores/me/recebimento/conectar", { params: { query: { destino: "app" } } }));
      const r = await WebBrowser.openAuthSessionAsync(url!, "bikinho://perfil");
      if (r.type !== "success") return null;
      return new URL(r.url).searchParams.get("recebimento");
    },
    onSuccess: (resultado) => {
      if (resultado) toast(RETORNO[resultado] ?? RETORNO.erro);
      qc.invalidateQueries({ queryKey: ["recebimento"] });
    },
  });
  const desconectar = useMutation({
    mutationFn: () => dados(api.DELETE("/api/v1/prestadores/me/recebimento")),
    onSuccess: () => { toast("Conta desconectada."); qc.invalidateQueries({ queryKey: ["recebimento"] }); },
  });

  if (!s.data?.exigido) return null;
  const ok = !!s.data.conectado;
  return (
    <Cartao style={{ gap: 12 }}>
      <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
        <T v="h2">Receber pagamentos</T>
        <Pilula cor={ok ? cor.verde : cor.ambar} fundo={ok ? cor.verdeFundo : cor.ambarFundo} texto={ok ? "Conectado" : "Pendente"} />
      </View>
      <T v="sub" style={{ fontSize: 14 }}>
        {ok ? "Sua conta do Mercado Pago está conectada. O valor de cada bico cai direto nela."
          : "Conecte sua conta do Mercado Pago para aceitar bicos. O valor de cada bico cai direto nela."}
      </T>
      <Aviso erro={conectar.error ?? desconectar.error} />
      {ok ? <Botao titulo="Desconectar" tipo="contorno" pequeno carregando={desconectar.isPending} onPress={() => desconectar.mutate()} />
        : <Botao titulo="Conectar Mercado Pago" carregando={conectar.isPending} onPress={() => conectar.mutate()} />}
    </Cartao>
  );
}
