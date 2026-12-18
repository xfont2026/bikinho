import { reais } from "@bikinho/api-client";
import { useRouter } from "expo-router";
import { RefreshControl, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { ConvitePush } from "@/componentes/AvisosPush";
import { BicoContratante } from "@/componentes/BicoContratante";
import { Aviso, Botao, Carregando, Indicador, T, Vazio } from "@/componentes/ui";
import { useMeusBicos } from "@/prestador";
import { cor } from "@/tema";

/** Primeiro o que pede ação do contratante. */
const PRIORIDADE = ["AGUARDANDO_PAGAMENTO", "CONCLUIDO", "EM_CONTESTACAO", "ACEITO", "ABERTO", "PAGO", "CANCELADO"];

export default function MeusBicos() {
  const ins = useSafeAreaInsets();
  const router = useRouter();
  const q = useMeusBicos();
  const l = [...(q.data?.itens ?? [])].sort((a, b) => PRIORIDADE.indexOf(a.status!) - PRIORIDADE.indexOf(b.status!));
  const n = (...s: string[]) => l.filter((b) => s.includes(b.status ?? "")).length;
  const suaVez = n("AGUARDANDO_PAGAMENTO", "CONCLUIDO");
  const pago = l.filter((b) => b.status === "PAGO").reduce((t, b) => t + (b.split?.contratantePagaCentavos ?? 0), 0);

  return (
    <ScrollView style={{ flex: 1 }} contentContainerStyle={{ padding: 20, paddingTop: ins.top + 20, paddingBottom: 32, gap: 14 }}
      refreshControl={<RefreshControl refreshing={q.isRefetching} onRefresh={() => { q.refetch(); }} tintColor={cor.tinta} />}>
      <View style={{ gap: 4 }}>
        <T v="titulo">Meus bicos</T>
        <T v="sub">Quando alguém aceitar, pague o Pix para confirmar. Depois do serviço, confirme para liberar o pagamento.</T>
      </View>

      <View style={{ flexDirection: "row", gap: 8 }}>
        <Indicador rotulo="Sua vez" valor={String(suaVez)} destaque={suaVez > 0} />
        <Indicador rotulo="Em andamento" valor={String(n("ACEITO", "EM_CONTESTACAO"))} />
        <Indicador rotulo="Total pago" valor={reais(pago)} />
      </View>

      <ConvitePush contratante />
      <Aviso erro={q.error} />
      {q.isLoading ? <Carregando /> : l.length ? l.map((b) => <BicoContratante key={b.id} bico={b} />) : (
        <Vazio acao={<Botao titulo="Publicar o primeiro bico" onPress={() => router.push("/publicar")} />}>
          Nenhum bico publicado ainda. Descreva um serviço pequeno e alguém do bairro aceita.
        </Vazio>
      )}
    </ScrollView>
  );
}
