import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { api, dados } from "../api";
import { BicoCard } from "../componentes/BicoCard";
import { AvisoErro } from "../componentes/Erro";
import { Carregando, Vazio } from "../componentes/Estado";
import { useToast } from "../componentes/Toast";
import { usePerfilPrestador, useSalvarArea } from "./usePrestador";

export function BicosPerto() {
  const toast = useToast();
  const perfil = usePerfilPrestador();
  const salvar = useSalvarArea();
  const categorias = useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")) });
  const [filtro, setFiltro] = useState<string>("todos");
  const area = perfil.data?.area;
  const [raio, setRaio] = useState(5);
  useEffect(() => { if (area?.raioKm) setRaio(area.raioKm); }, [area?.raioKm]);

  const proximos = useQuery({
    queryKey: ["bicos", "proximos", filtro],
    queryFn: () => dados(api.GET("/api/v1/bicos/proximos", {
      params: { query: { categoria: filtro === "todos" || filtro === "minhas" ? undefined : filtro, somenteHabilidades: filtro === "minhas" } },
    })),
    enabled: !!area,
  });

  if (perfil.isLoading) return <Carregando />;
  if (!area) {
    return (
      <Vazio acao={<Link className="btn bico" to="/perfil">Definir onde atendo</Link>}>
        Antes de ver bicos, diga de onde você sai e até onde topa ir.
      </Vazio>
    );
  }

  const itens = proximos.data?.itens ?? [];
  const fora = proximos.data?.foraDoRaio ?? 0;
  return (
    <>
      <div className="cabeca">
        <h1>Bicos perto de você</h1>
        <p className="sub">Só aparecem bicos dentro do seu raio, do mais perto para o mais longe.</p>
      </div>
      <div className="painel" style={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: 16, marginBottom: 16, padding: "14px 20px" }}>
        <div style={{ flex: "1 1 180px" }}><b>Raio de atendimento</b><div className="sub" style={{ fontSize: 14 }}>a partir de {area.bairro ?? "sua base"}</div></div>
        <input type="range" min={1} max={30} step={1} value={raio} aria-label="Raio de atendimento em km" style={{ flex: "2 1 200px" }}
          onChange={(e) => setRaio(Number(e.target.value))}
          onPointerUp={() => salvar.mutate({ ...area, lat: area.lat!, lng: area.lng!, raioKm: raio }, { onSuccess: () => toast(`Raio atualizado para ${raio} km.`) })}
          onKeyUp={() => salvar.mutate({ ...area, lat: area.lat!, lng: area.lng!, raioKm: raio })} />
        <output style={{ fontFamily: "var(--titulo)", fontWeight: 700, fontSize: 22, minWidth: 64, textAlign: "right" }}>{raio} km</output>
      </div>
      <div className="chips" role="group" aria-label="Filtrar por categoria">
        {[["todos", "Todos"], ["minhas", "Minhas habilidades"], ...(categorias.data ?? []).map((c) => [c.id!, c.nome!])].map(([k, l]) => (
          <button key={k} type="button" className="chip" aria-pressed={filtro === k} onClick={() => setFiltro(k)}>{l}</button>
        ))}
      </div>
      <AvisoErro erro={proximos.error} />
      {proximos.isLoading ? <Carregando /> : itens.length ? (
        <div className="lista">{itens.map((b) => <BicoCard key={b.id} bico={b} perfil="PRESTADOR" />)}</div>
      ) : (
        <Vazio>Nenhum bico aberto no seu raio com esse filtro. Aumente o raio ou troque a categoria.</Vazio>
      )}
      {fora > 0 && <p className="nota">{fora} bico{fora > 1 ? "s" : ""} aberto{fora > 1 ? "s" : ""} fora do seu raio de {area.raioKm} km não aparece{fora > 1 ? "m" : ""} aqui.</p>}
    </>
  );
}
