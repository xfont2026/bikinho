import { useState } from "react";
import { Pressable, View } from "react-native";
import { buscarCep, posicaoAtual } from "@/prestador";
import { cor, fonte } from "@/tema";
import { Aviso, Campo, mensagemDeErro, T } from "./ui";

export type Local = {
  cep: string;
  logradouro?: string;
  bairro: string;
  cidade: string;
  ponto: [number, number] | null;
};

/**
 * CEP → rua, bairro, cidade e ponto no mapa (API: ViaCEP + geocoder); "Usar minha localização" pega o GPS do aparelho
 * e pergunta à API o bairro e a cidade. Usado no Perfil do prestador e no Publicar do contratante.
 */
export function useLocalizacao(aoAcharRua?: (logradouro: string) => void) {
  const [local, setLocal] = useState<Local>({ cep: "", bairro: "", cidade: "", ponto: null });
  const [buscando, setBuscando] = useState(false);
  const [aviso, setAviso] = useState<string | null>(null);

  async function mudarCep(valor: string) {
    const cep = valor.replace(/\D/g, "").slice(0, 8);
    setLocal((l) => ({ ...l, cep }));
    setAviso(null);
    if (cep.length !== 8) return;
    setBuscando(true);
    try {
      const e = await buscarCep(cep);
      const ponto: [number, number] | null = e.lat != null && e.lng != null ? [e.lat, e.lng] : null;
      setLocal({ cep, logradouro: e.logradouro ?? undefined, bairro: e.bairro ?? "", cidade: e.cidade ?? "", ponto });
      if (e.logradouro) aoAcharRua?.(e.logradouro);
      if (!ponto) setAviso("Achamos o CEP, mas não o ponto no mapa. Toque em “Usar minha localização”.");
      else if (e.precisao === "cidade") setAviso("Esse CEP só nos deu o centro da cidade. Se puder, use sua localização.");
    } catch (x) {
      setLocal((l) => ({ ...l, ponto: null }));
      setAviso(mensagemDeErro(x));
    } finally {
      setBuscando(false);
    }
  }

  async function usarGps() {
    setBuscando(true);
    setAviso(null);
    try {
      const p = await posicaoAtual();
      if (!p) return setAviso("Sem permissão de localização. Use o CEP.");
      setLocal((l) => ({ ...l, ponto: [p.lat, p.lng], bairro: p.bairro ?? l.bairro, cidade: p.cidade ?? l.cidade }));
    } catch {
      setAviso("Não foi possível pegar sua localização. Use o CEP.");
    } finally {
      setBuscando(false);
    }
  }

  return { local, setLocal, mudarCep, usarGps, buscando, aviso };
}

/** CEP + "Usar minha localização" + bairro editável, com o que foi encontrado embaixo. */
export function CampoLocalizacao({ loc, rotulo, dicaCep }: {
  loc: ReturnType<typeof useLocalizacao>;
  rotulo: string;
  dicaCep?: string;
}) {
  const { local, setLocal, mudarCep, usarGps, buscando, aviso } = loc;
  const cep = local.cep.length > 5 ? `${local.cep.slice(0, 5)}-${local.cep.slice(5)}` : local.cep;
  return (
    <View style={{ gap: 10 }}>
      <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
        <T v="rotulo">{rotulo}</T>
        <Pressable onPress={usarGps} disabled={buscando} hitSlop={8} accessibilityRole="button">
          <T style={{ fontFamily: fonte.forte, fontSize: 14, textDecorationLine: "underline" }}>
            {buscando ? "Procurando…" : "Usar minha localização"}
          </T>
        </Pressable>
      </View>
      <Campo rotulo="CEP" keyboardType="number-pad" maxLength={9} placeholder="04010-000" autoComplete="postal-code"
        value={cep} onChangeText={mudarCep} dica={dicaCep} />
      <Campo rotulo="Bairro" value={local.bairro} onChangeText={(b) => setLocal({ ...local, bairro: b })} maxLength={60}
        dica={local.cidade ? `${local.cidade}${local.ponto ? " · ponto no mapa ok" : ""}` : undefined} />
      {aviso && <Aviso tipo="info">{aviso}</Aviso>}
      {!aviso && !local.ponto && !buscando && local.cep.length === 0 && (
        <T v="pequeno" style={{ color: cor.suave }}>Digite o CEP ou use sua localização.</T>
      )}
    </View>
  );
}
