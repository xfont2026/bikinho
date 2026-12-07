import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { BAIRROS, bairroMaisProximo, NOMES_BAIRROS } from "../bairros";
import { AvisoErro } from "../componentes/Erro";
import { Recebimento } from "../componentes/Recebimento";
import { Carregando } from "../componentes/Estado";
import { useToast } from "../componentes/Toast";
import { telefone } from "../formato";
import { useSessao } from "../sessao";
import { usePerfilPrestador, useSalvarArea } from "./usePrestador";
import { PainelPrivacidade } from "../componentes/Privacidade";

export function PerfilPrestador() {
  const { me } = useSessao();
  const toast = useToast();
  const navegar = useNavigate();
  const qc = useQueryClient();
  const perfil = usePerfilPrestador();
  const categorias = useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")) });
  const salvarArea = useSalvarArea();

  const [bairro, setBairro] = useState("Vila Mariana");
  const [ponto, setPonto] = useState<[number, number] | null>(null);
  const [raio, setRaio] = useState(5);
  const primeiraVez = perfil.isSuccess && !perfil.data.area;

  useEffect(() => {
    const a = perfil.data?.area;
    if (a) { setRaio(a.raioKm ?? 5); if (a.bairro) setBairro(a.bairro); setPonto([a.lat!, a.lng!]); }
  }, [perfil.data?.area]);

  const habilidades = useMutation({
    mutationFn: (cats: string[]) => dados(api.PUT("/api/v1/prestadores/me/habilidades", { body: { categorias: cats } })),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["prestador"] }),
  });

  function usarLocalizacao() {
    navigator.geolocation?.getCurrentPosition(
      (p) => { setPonto([p.coords.latitude, p.coords.longitude]); setBairro(bairroMaisProximo(p.coords.latitude, p.coords.longitude)); },
      () => toast("Não foi possível pegar sua localização. Escolha o bairro."),
    );
  }

  function salvar(e: FormEvent) {
    e.preventDefault();
    const [lat, lng] = ponto ?? BAIRROS[bairro];
    salvarArea.mutate({ lat, lng, raioKm: raio, bairro, cidade: "São Paulo" }, {
      onSuccess: () => { toast("Área de atendimento salva."); if (primeiraVez) navegar("/bicos"); },
    });
  }

  if (perfil.isLoading) return <Carregando />;
  const minhas = perfil.data?.habilidades ?? [];
  const rep = perfil.data?.reputacao;

  return (
    <>
      <div className="cabeca">
        <h1>{me?.nome}</h1>
        <p className="sub">Prestador · {telefone(me?.telefone)}{rep?.avaliacoes ? ` · ${String(rep.media).replace(".", ",")} ★ em ${rep.avaliacoes} avaliaç${rep.avaliacoes > 1 ? "ões" : "ão"}` : ""}</p>
      </div>
      <Recebimento />
      {primeiraVez && <div className="aviso info">Primeiro passo: diga de onde você sai e até onde topa ir. Depois os bicos do seu raio aparecem.</div>}
      <div className="duas">
        <form className="painel" onSubmit={salvar}>
          <h2 style={{ marginBottom: 16 }}>Onde você atende</h2>
          <AvisoErro erro={salvarArea.error} />
          <label className="campo">
            Bairro de base
            <select value={bairro} onChange={(e) => { setBairro(e.target.value); setPonto(null); }}>
              {NOMES_BAIRROS.map((n) => <option key={n}>{n}</option>)}
            </select>
            <button type="button" className="link-btn" style={{ alignSelf: "flex-start" }} onClick={usarLocalizacao}>Usar minha localização</button>
          </label>
          <label className="campo">
            Raio de atendimento: <b>{raio} km</b>
            <input type="range" min={1} max={30} step={1} value={raio} onChange={(e) => setRaio(Number(e.target.value))} />
            <span className="dica">Até onde você topa ir para fazer um bico.</span>
          </label>
          <button className="btn bico" disabled={salvarArea.isPending}>Salvar área</button>
        </form>
        <div className="painel">
          <h2 style={{ marginBottom: 6 }}>Habilidades</h2>
          <p className="sub" style={{ marginBottom: 14 }}>Toque para ligar ou desligar. Usado no filtro "Minhas habilidades" e para o contratante ver quem faz o serviço.</p>
          <AvisoErro erro={habilidades.error} />
          <div className="chips quebra">
            {categorias.data?.map((c) => {
              const on = minhas.includes(c.id!);
              return (
                <button key={c.id} type="button" className="chip" aria-pressed={on} disabled={habilidades.isPending}
                  onClick={() => habilidades.mutate(on ? minhas.filter((x) => x !== c.id) : [...minhas, c.id!])}>
                  {c.nome}
                </button>
              );
            })}
          </div>
        </div>
      </div>
      <div style={{ marginTop: 16 }}><PainelPrivacidade /></div>
    </>
  );
}
