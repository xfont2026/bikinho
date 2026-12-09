import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "expo-router";
import { useEffect, useState } from "react";
import { Pressable, View } from "react-native";
import { api, dados } from "@/api";
import { AjustePush } from "@/componentes/AvisosPush";
import { CampoLocalizacao, useLocalizacao } from "@/componentes/Localizacao";
import { CartaoPrivacidade } from "@/componentes/Privacidade";
import { Recebimento } from "@/componentes/Recebimento";
import { useToast } from "@/componentes/Toast";
import { Aviso, Botao, Cartao, Carregando, Chip, T, Tela } from "@/componentes/ui";
import { telefone } from "@/formato";
import { useCategorias, usePerfilPrestador, useSalvarArea } from "@/prestador";
import { useSessao } from "@/sessao";
import { cor, fonte } from "@/tema";

const RAIOS = [2, 5, 8, 12, 20, 30];

export default function Perfil() {
  const { me, sair } = useSessao();
  const toast = useToast();
  const router = useRouter();
  const qc = useQueryClient();
  const perfil = usePerfilPrestador();
  const categorias = useCategorias();
  const salvarArea = useSalvarArea();

  const loc = useLocalizacao();
  const { setLocal } = loc;
  const [raio, setRaio] = useState(5);
  const area = perfil.data?.area;
  const primeiraVez = perfil.isSuccess && !area;

  useEffect(() => {
    if (area) {
      setRaio(area.raioKm ?? 5);
      setLocal({ cep: "", bairro: area.bairro ?? "", cidade: area.cidade ?? "", ponto: [area.lat!, area.lng!] });
    }
  }, [area, setLocal]);

  const habilidades = useMutation({
    mutationFn: (cats: string[]) => dados(api.PUT("/api/v1/prestadores/me/habilidades", { body: { categorias: cats } })),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["prestador"] }),
  });

  function salvar() {
    const { ponto, bairro, cidade } = loc.local;
    if (!ponto) return toast("Informe o CEP de onde você sai ou use sua localização.");
    const [lat, lng] = ponto;
    salvarArea.mutate({ lat, lng, raioKm: raio, bairro: bairro.trim() || undefined, cidade: cidade || undefined }, {
      onSuccess: () => { toast("Área de atendimento salva."); if (primeiraVez) router.push("/"); },
    });
  }

  if (perfil.isLoading) return <Tela><Carregando /></Tela>;
  const minhas = perfil.data?.habilidades ?? [];
  const rep = perfil.data?.reputacao;

  return (
    <Tela titulo={me?.nome ?? "Perfil"}
      sub={`${telefone(me?.telefone)}${rep?.avaliacoes ? `  ·  nota ${String(rep.media).replace(".", ",")} em ${rep.avaliacoes} avaliaç${rep.avaliacoes > 1 ? "ões" : "ão"}` : ""}`}>
      <Recebimento />

      {primeiraVez && <Aviso tipo="info">Primeiro passo: diga de onde você sai e até onde topa ir. Depois os bicos do seu raio aparecem.</Aviso>}

      <Cartao style={{ gap: 14 }}>
        <T v="h2">Onde você atende</T>
        <Aviso erro={salvarArea.error} />

        <CampoLocalizacao loc={loc} rotulo="Saindo de" dicaCep="O CEP de casa serve. O endereço não aparece para ninguém." />

        <View style={{ gap: 8 }}>
          <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "baseline" }}>
            <T v="rotulo">Até onde topa ir</T>
            <T v="valor">{raio} km</T>
          </View>
          <View style={{ flexDirection: "row", gap: 6 }}>
            {RAIOS.map((r) => (
              <Pressable key={r} onPress={() => setRaio(r)} accessibilityRole="button" accessibilityState={{ selected: raio === r }}
                style={{
                  flex: 1, minHeight: 40, borderRadius: 6, borderWidth: 1, alignItems: "center", justifyContent: "center",
                  borderColor: raio === r ? cor.suaveLaranja : cor.linha, backgroundColor: raio === r ? cor.suaveLaranja : cor.superficie,
                }}>
                <T style={{ fontFamily: fonte.forte, fontSize: 14, color: raio === r ? cor.destaqueEscuro : cor.suave }}>{r}</T>
              </Pressable>
            ))}
          </View>
        </View>

        <Botao titulo="Salvar área" carregando={salvarArea.isPending} disabled={loc.buscando} onPress={salvar} />
      </Cartao>

      <Cartao style={{ gap: 12 }}>
        <T v="h2">O que você faz</T>
        <T v="sub" style={{ fontSize: 14 }}>Toque para ligar ou desligar. Usado no filtro “Minhas habilidades”.</T>
        <Aviso erro={habilidades.error} />
        <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
          {categorias.data?.map((c) => {
            const on = minhas.includes(c.id!);
            return (
              <Chip key={c.id} titulo={c.nome!} ativo={on} disabled={habilidades.isPending}
                onPress={() => habilidades.mutate(on ? minhas.filter((x) => x !== c.id) : [...minhas, c.id!])} />
            );
          })}
        </View>
      </Cartao>

      <AjustePush />

      <CartaoPrivacidade />

      <Botao titulo="Sair da conta" tipo="contorno" onPress={() => sair()} />
    </Tela>
  );
}
