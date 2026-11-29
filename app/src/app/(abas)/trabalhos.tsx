import { reais } from "@bikinho/api-client";
import { useRouter } from "expo-router";
import { RefreshControl, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { BicoItem } from "@/componentes/BicoItem";
import { Aviso, Botao, Carregando, T, Vazio } from "@/componentes/ui";
import { useMeusBicos, usePerfilPrestador } from "@/prestador";
import { cor } from "@/tema";

const PRIORIDADE = ["ACEITO", "AGUARDANDO_PAGAMENTO", "CONCLUIDO", "PAGO", "ABERTO", "CANCELADO"];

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

      <View style={{ flexDirection: "row", backgroundColor: cor.superficie, borderColor: cor.linha, borderWidth: 1, borderRadius: 10 }}>
        <Numero rotulo="Já recebido" valor={reais(recebido)} />
        <Numero rotulo="A receber" valor={reais(aReceber)} borda />
        <Numero rotulo={`Nota (${rep?.avaliacoes ?? 0})`} valor={rep?.media != null ? String(rep.media).replace(".", ",") : "—"} borda />
      </View>

      <Aviso erro={q.error} />
      {q.isLoading ? <Carregando /> : l.length ? l.map((b) => <BicoItem key={b.id} bico={b} />) : (
        <Vazio acao={<Botao titulo="Ver bicos perto" onPress={() => router.push("/")} />}>Você ainda não pegou nenhum bico.</Vazio>
      )}
    </ScrollView>
  );
}

function Numero({ rotulo, valor, borda }: { rotulo: string; valor: string; borda?: boolean }) {
  return (
    <View style={{ flex: 1, padding: 14, gap: 2, borderLeftWidth: borda ? 1 : 0, borderLeftColor: cor.linha }}>
      <T v="pequeno">{rotulo}</T>
      <T v="valor" style={{ fontSize: 18 }} numberOfLines={1} adjustsFontSizeToFit>{valor}</T>
    </View>
  );
}
