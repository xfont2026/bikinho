import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "expo-router";
import { useEffect, useState } from "react";
import { Pressable, View } from "react-native";
import { api, dados } from "@/api";
import { BAIRROS, NOMES_BAIRROS } from "@/bairros";
import { AjustePush } from "@/componentes/AvisosPush";
import { CartaoPrivacidade } from "@/componentes/Privacidade";
import { Recebimento } from "@/componentes/Recebimento";
import { useToast } from "@/componentes/Toast";
import { Aviso, Botao, Cartao, Carregando, Chip, T, Tela } from "@/componentes/ui";
import { telefone } from "@/formato";
import { posicaoAtual, useCategorias, usePerfilPrestador, useSalvarArea } from "@/prestador";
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

  const [bairro, setBairro] = useState("Vila Mariana");
  const [ponto, setPonto] = useState<[number, number] | null>(null);
  const [raio, setRaio] = useState(5);
  const [localizando, setLocalizando] = useState(false);
  const area = perfil.data?.area;
  const primeiraVez = perfil.isSuccess && !area;

  useEffect(() => {
    if (area) { setRaio(area.raioKm ?? 5); if (area.bairro) setBairro(area.bairro); setPonto([area.lat!, area.lng!]); }
  }, [area]);

  const habilidades = useMutation({
    mutationFn: (cats: string[]) => dados(api.PUT("/api/v1/prestadores/me/habilidades", { body: { categorias: cats } })),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["prestador"] }),
  });

  async function usarLocalizacao() {
    setLocalizando(true);
    try {
      const p = await posicaoAtual();
      if (!p) return toast("Sem permissão de localização. Escolha o bairro na lista.");
      setPonto([p.lat, p.lng]);
      setBairro(p.bairro);
    } catch {
      toast("Não foi possível pegar sua localização. Escolha o bairro.");
    } finally {
      setLocalizando(false);
    }
  }

  function salvar() {
    const [lat, lng] = ponto ?? BAIRROS[bairro];
    salvarArea.mutate({ lat, lng, raioKm: raio, bairro, cidade: "São Paulo" }, {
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

        <View style={{ gap: 8 }}>
          <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
            <T v="rotulo">Saindo de</T>
            <Pressable onPress={usarLocalizacao} disabled={localizando} hitSlop={8} accessibilityRole="button">
              <T style={{ fontFamily: fonte.forte, fontSize: 14, textDecorationLine: "underline" }}>
                {localizando ? "Localizando…" : "Usar minha localização"}
              </T>
            </Pressable>
          </View>
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {NOMES_BAIRROS.map((n) => <Chip key={n} titulo={n} ativo={bairro === n} onPress={() => { setBairro(n); setPonto(null); }} />)}
          </View>
        </View>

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
                  borderColor: raio === r ? cor.tinta : cor.linhaForte, backgroundColor: raio === r ? cor.tinta : cor.superficie,
                }}>
                <T style={{ fontFamily: fonte.forte, fontSize: 14, color: raio === r ? "#fff" : cor.tinta2 }}>{r}</T>
              </Pressable>
            ))}
          </View>
        </View>

        <Botao titulo="Salvar área" carregando={salvarArea.isPending} onPress={salvar} />
      </Cartao>

      <Cartao style={{ gap: 12 }}>
        <T v="h2">O que você faz</T>
        <T v="sub" style={{ fontSize: 14 }}>Toque para ligar ou desligar. Usado no filtro "Minhas habilidades".</T>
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
