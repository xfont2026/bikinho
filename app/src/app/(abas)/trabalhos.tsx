import { reais } from "@bikinho/api-client";
import { useRouter } from "expo-router";
import { RefreshControl, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { BicoItem } from "@/componentes/BicoItem";
import { Aviso, Botao, Carregando, Indicador, T, Vazio } from "@/componentes/ui";
import { useMeusBicos, usePerfilPrestador } from "@/prestador";
import { cor } from "@/tema";

const PRIORIDADE = ["EM_CONTESTACAO", "ACEITO", "AGUARDANDO_PAGAMENTO", "CONCLUIDO", "PAGO", "ABERTO", "CANCELADO"];

export default function Trabalhos() {
  const ins = useSafeAreaInsets();
  const router = useRouter();
  const q = useMeusBicos();
  const rep = usePerfilPrestador().data?.reputacao;
  const l = [...(q.data?.itens ?? [])].sort((a, b) => PRIORIDADE.indexOf(a.status!) - PRIORIDADE.indexOf(b.status!));
  const recebido = l.filter((b) => b.status === "PAGO").reduce((t, b) => t + (b.split?.prestadorRecebeCentavos ?? 0), 0);
  const aReceber = l.filter((b) => b.status === "ACEITO" || b.status === "CONCLUIDO")
    .reduce((t, b) => t + (b.split?.prestadorRecebeCentavos ?? 0), 0);

  return (
    <ScrollView style={{ flex: 1 }} contentContainerStyle={{ padding: 20, paddingTop: ins.top + 20, paddingBottom: 32, gap: 14 }}
      refreshControl={<RefreshControl refreshing={q.isRefetching} onRefresh={() => { q.refetch(); }} tintColor={cor.tinta} />}>
      <T v="titulo">Meus trabalhos</T>

      <View style={{ flexDirection: "row", gap: 8 }}>
        <Indicador rotulo="A receber" valor={reais(aReceber)} destaque={aReceber > 0} />
        <Indicador rotulo="Já recebido" valor={reais(recebido)} />
        <Indicador rotulo={`Nota (${rep?.avaliacoes ?? 0})`} valor={rep?.media != null ? String(rep.media).replace(".", ",") : "—"} />
      </View>

      <Aviso erro={q.error} />
      {q.isLoading ? <Carregando /> : l.length ? l.map((b) => <BicoItem key={b.id} bico={b} />) : (
        <Vazio acao={<Botao titulo="Ver bicos perto" onPress={() => router.push("/")} />}>Você ainda não pegou nenhum bico.</Vazio>
      )}
    </ScrollView>
  );
}

