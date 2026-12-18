import { useRouter } from "expo-router";
import { useEffect, useState } from "react";
import { Pressable, View } from "react-native";
import { AjustePush } from "@/componentes/AvisosPush";
import { CampoLocalizacao, useLocalizacao } from "@/componentes/Localizacao";
import { CartaoPrivacidade } from "@/componentes/Privacidade";
import { Recebimento } from "@/componentes/Recebimento";
import { useToast } from "@/componentes/Toast";
import { EscolhaProfissoes } from "@/componentes/Profissoes";
import { Aviso, Botao, Cartao, Carregando, T, Tela } from "@/componentes/ui";
import { telefone } from "@/formato";
import { usePerfilPrestador, useSalvarArea, useSalvarProfissoes } from "@/prestador";
import { useSessao } from "@/sessao";
import { cor, fonte } from "@/tema";

const RAIOS = [2, 5, 8, 12, 20, 30];

export default function Perfil() {
  const { me, sair } = useSessao();
  const toast = useToast();
  const router = useRouter();
  const perfil = usePerfilPrestador();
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

  const profissoes = useSalvarProfissoes();

  function salvar() {
    const { ponto, bairro, cidade } = loc.local;
    if (!ponto) return toast("Informe o CEP de onde você sai ou use sua localização.");
    const [lat, lng] = ponto;
    salvarArea.mutate({ lat, lng, raioKm: raio, bairro: bairro.trim() || undefined, cidade: cidade || undefined }, {
      onSuccess: () => { toast("Área de atendimento salva."); if (primeiraVez) router.push("/"); },
    });
  }

  if (perfil.isLoading) return <Tela><Carregando /></Tela>;
  const minhas = perfil.data?.profissoes ?? [];
  // quem marcou só categorias antes das profissões continua recebendo bicos; o aviso pede para escolher as profissões
  const soCategorias = minhas.length === 0 && (perfil.data?.habilidades?.length ?? 0) > 0;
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
        <T v="sub" style={{ fontSize: 14 }}>Marque as profissões em que você tem prática. Elas definem o filtro “Minhas habilidades” e os avisos de bico novo.</T>
        {soCategorias && <Aviso tipo="info">Você tinha marcado tipos de serviço. Agora escolha suas profissões para receber os bicos certos.</Aviso>}
        <Aviso erro={profissoes.error} />
        <EscolhaProfissoes selecionadas={minhas} onChange={(ids) => profissoes.mutate(ids)} />
      </Cartao>

      <AjustePush />

      <CartaoPrivacidade />

      <Botao titulo="Sair da conta" tipo="contorno" onPress={() => sair()} />
    </Tela>
  );
}
