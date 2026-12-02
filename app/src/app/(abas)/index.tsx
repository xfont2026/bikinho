import { useQuery } from "@tanstack/react-query";
import { useRouter } from "expo-router";
import { useState } from "react";
import { RefreshControl, ScrollView, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { api, dados } from "@/api";
import { ConvitePush } from "@/componentes/AvisosPush";
import { BicoItem } from "@/componentes/BicoItem";
import { useRecebimento } from "@/componentes/Recebimento";
import { Aviso, Botao, Carregando, Chip, T, Vazio } from "@/componentes/ui";
import { useCategorias, usePerfilPrestador } from "@/prestador";
import { cor } from "@/tema";

export default function BicosPerto() {
  const ins = useSafeAreaInsets();
  const router = useRouter();
  const perfil = usePerfilPrestador();
  const categorias = useCategorias();
  const [filtro, setFiltro] = useState("todos");
  const recebimento = useRecebimento().data;
  const area = perfil.data?.area;

  const proximos = useQuery({
    queryKey: ["bicos", "proximos", filtro],
    queryFn: () => dados(api.GET("/api/v1/bicos/proximos", {
      params: { query: { categoria: filtro === "todos" || filtro === "minhas" ? undefined : filtro, somenteHabilidades: filtro === "minhas" } },
    })),
    enabled: !!area,
  });

  const itens = proximos.data?.itens ?? [];
  const fora = proximos.data?.foraDoRaio ?? 0;
  const filtros = [["todos", "Todos"], ["minhas", "Minhas habilidades"], ...(categorias.data ?? []).map((c) => [c.id!, c.nome!])];

  return (
    <ScrollView style={{ flex: 1 }} contentContainerStyle={{ paddingTop: ins.top + 20, paddingBottom: 32, gap: 14 }}
      refreshControl={<RefreshControl refreshing={proximos.isRefetching} onRefresh={() => { proximos.refetch(); }} tintColor={cor.tinta} />}>
      <View style={{ paddingHorizontal: 20, gap: 4 }}>
        <T v="titulo">Bicos perto</T>
        {area && <T v="sub">Até {String(area.raioKm).replace(".", ",")} km de {area.bairro ?? "sua base"}, do mais perto ao mais longe.</T>}
      </View>

      {perfil.isLoading ? <Carregando /> : !area ? (
        <View style={{ paddingHorizontal: 20 }}>
          <Vazio acao={<Botao titulo="Definir onde atendo" onPress={() => router.push("/perfil")} />}>
            Antes de ver bicos, diga de onde você sai e até onde topa ir.
          </Vazio>
        </View>
      ) : (
        <>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: 20, gap: 6 }}>
            {filtros.map(([k, l]) => <Chip key={k} titulo={l} ativo={filtro === k} onPress={() => setFiltro(k)} />)}
          </ScrollView>
          <View style={{ paddingHorizontal: 20, gap: 12 }}>
            {recebimento?.exigido && !recebimento.conectado && (
              <Vazio acao={<Botao titulo="Conectar Mercado Pago" pequeno onPress={() => router.push("/perfil")} />}>
                Para aceitar bicos, conecte sua conta do Mercado Pago no Perfil. É onde o dinheiro cai.
              </Vazio>
            )}
            <ConvitePush />
            <Aviso erro={proximos.error} />
            {proximos.isLoading ? <Carregando /> : itens.length ? itens.map((b) => <BicoItem key={b.id} bico={b} />) : (
              <Vazio acao={<Botao titulo="Aumentar o raio" tipo="contorno" onPress={() => router.push("/perfil")} />}>
                Nenhum bico aberto no seu raio com esse filtro.
              </Vazio>
            )}
            {fora > 0 && (
              <T v="pequeno">
                {fora} bico{fora > 1 ? "s" : ""} aberto{fora > 1 ? "s" : ""} fora do seu raio não aparece{fora > 1 ? "m" : ""} aqui.
              </T>
            )}
          </View>
        </>
      )}
    </ScrollView>
  );
}
