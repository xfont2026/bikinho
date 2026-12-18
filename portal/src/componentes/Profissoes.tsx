import { useQuery } from "@tanstack/react-query";
import { useMemo, useState } from "react";
import { api, dados } from "../api";

/** Máximo aceito pela API (PrestadorService.MAX_PROFISSOES). */
export const MAX_PROFISSOES = 15;

/** Catálogo público de profissões, juntas por grupo ("Construção e manutenção" › Eletricista…). Muda pouco. */
export function useProfissoes() {
  return useQuery({
    queryKey: ["profissoes"],
    queryFn: () => dados(api.GET("/api/v1/profissoes")),
    staleTime: 10 * 60_000,
  });
}

/** Compara sem acento e sem caixa: "tecnico" acha "Técnico de celulares". */
export function normalizar(t: string) {
  return t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
}

/**
 * Escolha múltipla de profissões com busca. Cada toque já salva (onChange recebe a lista nova), como era com as
 * habilidades. Passando do limite, o chip fica desabilitado até desmarcar outro.
 */
export function EscolhaProfissoes({ selecionadas, onChange, salvando }: {
  selecionadas: string[];
  onChange: (ids: string[]) => void;
  salvando?: boolean;
}) {
  const grupos = useProfissoes();
  const [busca, setBusca] = useState("");
  const termo = normalizar(busca.trim());
  const cheio = selecionadas.length >= MAX_PROFISSOES;

  const visiveis = useMemo(() => (grupos.data ?? [])
    .map((g) => ({
      nome: g.nome ?? "",
      profissoes: (g.profissoes ?? []).filter((p) => !termo || normalizar(`${p.nome} ${g.nome}`).includes(termo)),
    }))
    .filter((g) => g.profissoes.length > 0), [grupos.data, termo]);

  const nomes = useMemo(() => {
    const m = new Map<string, string>();
    grupos.data?.forEach((g) => g.profissoes?.forEach((p) => m.set(p.id!, p.nome!)));
    return m;
  }, [grupos.data]);

  function alternar(id: string) {
    const on = selecionadas.includes(id);
    if (!on && cheio) return;
    onChange(on ? selecionadas.filter((x) => x !== id) : [...selecionadas, id]);
  }

  return (
    <div className="profissoes">
      <div className="profissoes-topo">
        <input type="search" placeholder="Buscar profissão (ex.: eletricista, babá, DJ)" value={busca}
          onChange={(e) => setBusca(e.target.value)} aria-label="Buscar profissão" />
        <span className={`contador${cheio ? " cheio" : ""}`} aria-live="polite">{selecionadas.length} de {MAX_PROFISSOES}</span>
      </div>
      {selecionadas.length > 0 && (
        <div className="chips quebra escolhidas" aria-label="Profissões escolhidas">
          {selecionadas.map((id) => (
            <button key={id} type="button" className="chip" aria-pressed="true" disabled={salvando} onClick={() => alternar(id)}
              title="Tocar para remover">
              {nomes.get(id) ?? id} <span aria-hidden="true">×</span>
            </button>
          ))}
        </div>
      )}
      {grupos.isLoading && <p className="sub">Carregando profissões…</p>}
      {grupos.isSuccess && visiveis.length === 0 && <p className="sub">Nenhuma profissão com “{busca}”. Tente outra palavra.</p>}
      {visiveis.map((g) => (
        <fieldset key={g.nome} className="grupo-profissoes">
          <legend>{g.nome}</legend>
          <div className="chips quebra">
            {g.profissoes.map((p) => {
              const on = selecionadas.includes(p.id!);
              return (
                <button key={p.id} type="button" className="chip" aria-pressed={on} disabled={salvando || (!on && cheio)}
                  onClick={() => alternar(p.id!)}>
                  {p.nome}
                </button>
              );
            })}
          </div>
        </fieldset>
      ))}
      {cheio && <p className="dica">Você chegou ao limite de {MAX_PROFISSOES}. Desmarque uma para escolher outra.</p>}
    </div>
  );
}
