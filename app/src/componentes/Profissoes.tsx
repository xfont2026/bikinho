import { useMemo, useState } from "react";
import { TextInput, View } from "react-native";
import { useProfissoes } from "@/prestador";
import { cor, fonte, raio } from "@/tema";
import { Chip, T } from "./ui";

/** Máximo aceito pela API (PrestadorService.MAX_PROFISSOES). */
export const MAX_PROFISSOES = 15;

/** Compara sem acento e sem caixa: "tecnico" acha "Técnico de celulares". */
export function normalizar(t: string) {
  return t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
}

/**
 * Lista de profissões por grupo, com busca. Com max = 1 vira escolha única (publicar um bico): tocar em outra troca.
 * Com mais, cada toque liga ou desliga, até o limite.
 */
export function EscolhaProfissoes({ selecionadas, onChange, max = MAX_PROFISSOES }: {
  selecionadas: string[];
  onChange: (ids: string[]) => void;
  max?: number;
}) {
  const grupos = useProfissoes();
  const [busca, setBusca] = useState("");
  const termo = normalizar(busca.trim());
  const unica = max === 1;
  const cheio = !unica && selecionadas.length >= max;

  const visiveis = useMemo(() => (grupos.data ?? [])
    .map((g) => ({
      nome: g.nome ?? "",
      profissoes: (g.profissoes ?? []).filter((p) => !termo || normalizar(`${p.nome} ${g.nome}`).includes(termo)),
    }))
    .filter((g) => g.profissoes.length > 0), [grupos.data, termo]);

  function tocar(id: string) {
    const on = selecionadas.includes(id);
    if (unica) return onChange(on ? [] : [id]);
    if (!on && cheio) return;
    onChange(on ? selecionadas.filter((x) => x !== id) : [...selecionadas, id]);
  }

  return (
    <View style={{ gap: 12 }}>
      <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
        <TextInput placeholder="Buscar (ex.: eletricista, babá)" placeholderTextColor={cor.suave} value={busca} onChangeText={setBusca}
          accessibilityLabel="Buscar profissão" autoCorrect={false}
          style={{
            flex: 1, minHeight: 44, borderWidth: 1.5, borderColor: cor.linha, borderRadius: raio.controle, paddingHorizontal: 12,
            backgroundColor: cor.superficie, fontFamily: fonte.texto, fontSize: 15, color: cor.tinta,
          }} />
        {!unica && (
          <View style={{ paddingHorizontal: 10, paddingVertical: 5, borderRadius: 99, backgroundColor: cheio ? cor.lima : cor.suaveLaranja }}>
            <T style={{ fontFamily: fonte.forte, fontSize: 13, color: cheio ? cor.tinta : cor.lilasTexto }}>{selecionadas.length} de {max}</T>
          </View>
        )}
      </View>
      {grupos.isLoading && <T v="pequeno">Carregando profissões…</T>}
      {grupos.isSuccess && visiveis.length === 0 && <T v="pequeno">Nenhuma profissão com “{busca}”. Tente outra palavra.</T>}
      {visiveis.map((g) => (
        <View key={g.nome} style={{ gap: 8 }}>
          <T style={{ fontFamily: fonte.forte, fontSize: 11, letterSpacing: 1.4, color: cor.suave }}>{g.nome.toUpperCase()}</T>
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {g.profissoes.map((p) => {
              const on = selecionadas.includes(p.id!);
              return <Chip key={p.id} titulo={p.nome!} ativo={on} disabled={!on && cheio} onPress={() => tocar(p.id!)} />;
            })}
          </View>
        </View>
      ))}
      {cheio && <T v="pequeno">Você chegou ao limite de {max}. Desmarque uma para escolher outra.</T>}
    </View>
  );
}
