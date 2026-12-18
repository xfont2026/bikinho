import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { reais } from "@bikinho/api-client";
import { useRouter } from "expo-router";
import { useEffect, useState } from "react";
import { Pressable, ScrollView, View } from "react-native";
import { api, dados } from "@/api";
import { CampoLocalizacao, useLocalizacao } from "@/componentes/Localizacao";
import { useToast } from "@/componentes/Toast";
import { Aviso, Botao, Campo, Cartao, Carregando, Chip, T, Tela } from "@/componentes/ui";
import { plural } from "@/formato";
import { EscolhaProfissoes } from "@/componentes/Profissoes";
import { useCategorias, useProfissoes } from "@/prestador";
import { cor, fonte, raio } from "@/tema";

const AJUSTES = [-30, -20, -10, 0, 10, 20, 30];

/** Data local (não UTC) daqui a n dias, em AAAA-MM-DD. */
function diaMais(n: number) {
  const d = new Date();
  d.setDate(d.getDate() + n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

function rotuloDia(n: number) {
  if (n === 0) return "Hoje";
  if (n === 1) return "Amanhã";
  const d = new Date();
  d.setDate(d.getDate() + n);
  return d.toLocaleDateString("pt-BR", { weekday: "short", day: "2-digit" }).replace(".", "");
}

function useAtrasado<T>(valor: T, ms = 350) {
  const [v, setV] = useState(valor);
  useEffect(() => { const t = setTimeout(() => setV(valor), ms); return () => clearTimeout(t); }, [valor, ms]);
  return v;
}

export default function Publicar() {
  const router = useRouter();
  const toast = useToast();
  const qc = useQueryClient();
  const categorias = useCategorias();

  const grupos = useProfissoes();
  const [profissao, setProfissao] = useState<string | null>(null);
  // "Outro tipo de serviço": sem profissão, a pessoa escolhe a categoria como antes
  const [outro, setOutro] = useState(false);
  const [categoriaId, setCategoriaId] = useState<string | null>(null);
  const [titulo, setTitulo] = useState("");
  const [quantidade, setQuantidade] = useState("2");
  const [dia, setDia] = useState(3);
  const [descricao, setDescricao] = useState("");
  const [endereco, setEndereco] = useState("");
  const [ajuste, setAjuste] = useState(0);
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  // o CEP preenche a rua; o número fica com a pessoa
  const loc = useLocalizacao((rua) => setEndereco((e) => (e.trim() ? e : `${rua}, `)));

  const escolhida = profissao ? grupos.data?.flatMap((g) => g.profissoes ?? []).find((p) => p.id === profissao) : undefined;
  const cat = escolhida
    ? categorias.data?.find((c) => c.id === escolhida.categoriaId)
    : outro ? (categorias.data?.find((c) => c.id === categoriaId) ?? categorias.data?.[0]) : undefined;
  const hora = cat?.unidade === "hora";
  const q = useAtrasado(Number(quantidade.replace(",", ".")) || 0);
  const est = useQuery({
    queryKey: ["estimativa", cat?.id, q, ajuste],
    queryFn: () => dados(api.POST("/api/v1/estimativas", { body: { categoriaId: cat!.id!, quantidade: q, ajustePct: ajuste } })),
    enabled: !!cat && q > 0,
    placeholderData: keepPreviousData,
  });
  const s = est.data?.split;

  async function publicar() {
    setErro(null);
    const { ponto, bairro, cidade, cep } = loc.local;
    if (!ponto || !cidade) return toast("Informe o CEP do serviço ou use sua localização.");
    if (!bairro.trim()) return toast("Diga o bairro do serviço.");
    setEnviando(true);
    try {
      const b = await dados(api.POST("/api/v1/bicos", {
        body: {
          categoriaId: cat!.id!, profissaoId: escolhida?.id, titulo: titulo.trim(), descricao: descricao.trim() || undefined, quantidade: q, ajustePct: ajuste,
          data: diaMais(dia), lat: ponto[0], lng: ponto[1], bairro: bairro.trim(), cidade, endereco: endereco.trim(),
          cep: cep.length === 8 ? cep : undefined,
        },
      }));
      const m = await dados(api.GET("/api/v1/bicos/{id}/prestadores-no-raio", { params: { path: { id: b.id! } } })).catch(() => null);
      qc.invalidateQueries({ queryKey: ["bicos"] });
      toast(m?.total ? `Piu! Bico publicado. ${m.total} prestador${m.total > 1 ? "es atendem" : " atende"} esse bairro.`
        : "Bico publicado. Ainda não há prestador nesse raio; ele aparece assim que alguém ampliar o raio.");
      setTitulo(""); setDescricao(""); setAjuste(0);
      router.navigate("/bicos");
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  if (categorias.isLoading || grupos.isLoading) return <Tela><Carregando /></Tela>;
  const pronto = !!cat && q > 0 && titulo.trim().length >= 3 && endereco.trim().length >= 5 && !!loc.local.ponto && !loc.buscando;

  return (
    <Tela titulo="Publicar um bico" sub="Escolha o profissional e descreva o serviço. O valor é estimado pelo tipo de serviço e pelo tempo; você pode ajustar até 30%.">
      <Aviso erro={erro ?? categorias.error ?? grupos.error} />

      <Cartao style={{ gap: 14 }}>
        <View style={{ gap: 8 }}>
          <T v="rotulo">Quem você procura</T>
          {escolhida || outro ? (
            <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", gap: 8 }}>
              <Chip titulo={escolhida ? escolhida.nome! : "Outro tipo de serviço"} ativo onPress={() => { setProfissao(null); setOutro(false); }} />
              <Pressable onPress={() => { setProfissao(null); setOutro(false); }} hitSlop={10} accessibilityRole="button">
                <T style={{ fontFamily: fonte.forte, fontSize: 14, textDecorationLine: "underline" }}>Trocar</T>
              </Pressable>
            </View>
          ) : (
            <>
              <EscolhaProfissoes max={1} selecionadas={[]} onChange={(ids) => setProfissao(ids[0] ?? null)} />
              <Chip titulo="Não achou? Outro tipo de serviço" onPress={() => setOutro(true)} />
            </>
          )}
          {escolhida && cat ? <T v="pequeno">Categoria: {cat.nome}. O aviso vai para quem faz esse tipo de serviço perto.</T> : null}
          {outro && (
            <>
              <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
                {categorias.data?.map((c) => <Chip key={c.id} titulo={c.nome!} ativo={cat?.id === c.id} onPress={() => setCategoriaId(c.id!)} />)}
              </View>
              {cat?.exemplos ? <T v="pequeno">{cat.exemplos}</T> : null}
            </>
          )}
        </View>
        <Campo rotulo="Título" placeholder="Ex.: Consertar a torneira da cozinha" maxLength={80} value={titulo} onChangeText={setTitulo} />
        <Campo rotulo={hora ? "Quantas horas, mais ou menos" : `Quantidade (${plural(cat?.unidade ?? "", 2)})`} keyboardType="decimal-pad"
          value={quantidade} onChangeText={setQuantidade} dica={hora ? "O tempo que alguém com prática levaria." : undefined} />
        <View style={{ gap: 8 }}>
          <T v="rotulo">Quando</T>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 6 }}>
            {Array.from({ length: 14 }, (_, n) => <Chip key={n} titulo={rotuloDia(n)} ativo={dia === n} onPress={() => setDia(n)} />)}
          </ScrollView>
        </View>
        <Campo rotulo="Descrição (opcional)" multiline maxLength={300} value={descricao} onChangeText={setDescricao}
          placeholder="O que precisa ser feito, o que já está disponível no local…" style={{ minHeight: 80, textAlignVertical: "top", paddingTop: 12 }} />
      </Cartao>

      <Cartao style={{ gap: 14 }}>
        <CampoLocalizacao loc={loc} rotulo="Onde é o serviço" />
        <Campo rotulo="Endereço completo" placeholder="Rua, número, complemento" maxLength={160} value={endereco} onChangeText={setEndereco}
          dica="Só aparece para o prestador depois que você paga. Antes ele vê o bairro e a distância." />
      </Cartao>

      <Cartao style={{ gap: 12, borderTopWidth: 3, borderTopColor: cor.destaque }}>
        <T v="pequeno">Valor estimado do bico</T>
        <T v="titulo" style={{ fontSize: 36, lineHeight: 40 }}>{reais(est.data?.valorCentavos)}</T>
        {cat && <T v="pequeno">{reais(cat.precoUnidadeCentavos)} por {cat.unidade} · mínimo {reais(cat.minimoCentavos)}</T>}
        <View style={{ gap: 6 }}>
          <T v="rotulo">Ajuste no valor</T>
          <View style={{ flexDirection: "row", gap: 4 }}>
            {AJUSTES.map((a) => (
              <Pressable key={a} onPress={() => setAjuste(a)} accessibilityRole="button" accessibilityState={{ selected: ajuste === a }}
                style={{ flex: 1, minHeight: 38, borderRadius: 8, borderWidth: 1, alignItems: "center", justifyContent: "center",
                  borderColor: ajuste === a ? cor.suaveLaranja : cor.linha, backgroundColor: ajuste === a ? cor.suaveLaranja : cor.superficie }}>
                <T style={{ fontFamily: fonte.forte, fontSize: 13, color: ajuste === a ? cor.destaqueEscuro : cor.suave }}>
                  {a > 0 ? `+${a}` : a}%
                </T>
              </Pressable>
            ))}
          </View>
        </View>
        <View style={{ borderTopWidth: 1, borderTopColor: cor.linha, paddingTop: 10, gap: 6 }}>
          <Linha rotulo={`Você paga (taxa de ${est.data?.taxaContratantePct ?? "—"}%)`} valor={reais(s?.contratantePagaCentavos)} />
          <Linha rotulo="Prestador recebe" valor={reais(s?.prestadorRecebeCentavos)} />
        </View>
        <View style={{ backgroundColor: cor.papel, borderRadius: raio.controle, padding: 12 }}>
          <T v="pequeno">Você só paga quando alguém aceitar. Se o serviço não sair como combinado, você contesta antes de confirmar.</T>
        </View>
      </Cartao>

      <Botao titulo="Publicar bico" carregando={enviando} disabled={!pronto || !est.data} onPress={publicar} />
    </Tela>
  );
}

function Linha({ rotulo, valor }: { rotulo: string; valor: string }) {
  return (
    <View style={{ flexDirection: "row", justifyContent: "space-between" }}>
      <T style={{ fontSize: 15 }}>{rotulo}</T>
      <T style={{ fontSize: 15, fontFamily: fonte.forte }}>{valor}</T>
    </View>
  );
}
