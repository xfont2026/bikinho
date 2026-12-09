import { useState } from "react";
import { api, dados } from "../api";
import { mensagemDeErro } from "./Erro";

export type Local = {
  cep: string;
  logradouro?: string;
  bairro: string;
  cidade: string;
  uf?: string;
  ponto: [number, number] | null;
  /** "rua", "bairro", "cidade" pelo CEP; "gps" pelo aparelho. */
  precisao?: string;
};

const VAZIO: Local = { cep: "", bairro: "", cidade: "", ponto: null };

function soDigitos(s: string) {
  return s.replace(/\D/g, "").slice(0, 8);
}

/**
 * CEP → rua, bairro, cidade e ponto no mapa (pela API: ViaCEP + geocoder). "Usar minha localização" pega o GPS do
 * navegador e pergunta à API o bairro e a cidade.
 */
export function useLocalizacao(aoAcharRua?: (logradouro: string) => void) {
  const [local, setLocal] = useState<Local>(VAZIO);
  const [buscando, setBuscando] = useState(false);
  const [aviso, setAviso] = useState<string | null>(null);

  async function buscarCep(valor: string) {
    const cep = soDigitos(valor);
    setLocal((l) => ({ ...l, cep }));
    setAviso(null);
    if (cep.length !== 8) return;
    setBuscando(true);
    try {
      const e = await dados(api.GET("/api/v1/enderecos/cep/{cep}", { params: { path: { cep } } }));
      const ponto: [number, number] | null = e.lat != null && e.lng != null ? [e.lat, e.lng] : null;
      setLocal({ cep, logradouro: e.logradouro ?? undefined, bairro: e.bairro ?? "", cidade: e.cidade ?? "", uf: e.uf ?? undefined,
        ponto, precisao: e.precisao ?? undefined });
      if (e.logradouro) aoAcharRua?.(e.logradouro);
      if (!ponto) setAviso("Achamos o endereço, mas não o ponto no mapa. Toque em “Usar minha localização”.");
      else if (e.precisao === "cidade") setAviso("Esse CEP só nos deu o centro da cidade. Se puder, use sua localização para ficar mais preciso.");
    } catch (x) {
      setLocal((l) => ({ ...l, ponto: null }));
      setAviso(mensagemDeErro(x));
    } finally {
      setBuscando(false);
    }
  }

  function usarGps() {
    if (!navigator.geolocation) return setAviso("Este navegador não informa a localização. Use o CEP.");
    setBuscando(true);
    navigator.geolocation.getCurrentPosition(
      async (p) => {
        const ponto: [number, number] = [p.coords.latitude, p.coords.longitude];
        setLocal((l) => ({ ...l, ponto, precisao: "gps" }));
        setAviso(null);
        try {
          const r = await dados(api.GET("/api/v1/enderecos/reverso", { params: { query: { lat: ponto[0], lng: ponto[1] } } }));
          setLocal((l) => ({ ...l, ponto, precisao: "gps", bairro: r.bairro ?? l.bairro, cidade: r.cidade ?? l.cidade,
            uf: r.uf ?? l.uf, cep: l.cep || (r.cep ?? "") }));
        } catch {
          // sem bairro pelo GPS: a pessoa digita
        } finally {
          setBuscando(false);
        }
      },
      () => { setBuscando(false); setAviso("Não foi possível pegar sua localização. Use o CEP."); },
      { enableHighAccuracy: true, timeout: 15000 },
    );
  }

  return { local, setLocal, buscarCep, usarGps, buscando, aviso };
}

export function cepFormatado(cep: string) {
  return cep.length > 5 ? `${cep.slice(0, 5)}-${cep.slice(5)}` : cep;
}

/** Campo de CEP + "usar minha localização" + bairro (editável) e o que foi encontrado. */
export function CampoLocalizacao({ loc, rotuloBairro = "Bairro", cepObrigatorio = false }: {
  loc: ReturnType<typeof useLocalizacao>;
  rotuloBairro?: string;
  cepObrigatorio?: boolean;
}) {
  const { local, setLocal, buscarCep, usarGps, buscando, aviso } = loc;
  return (
    <>
      <div className="linha2">
        <label className="campo">
          CEP
          <input inputMode="numeric" autoComplete="postal-code" maxLength={9} placeholder="04010-000" required={cepObrigatorio && !local.ponto}
            value={cepFormatado(local.cep)} onChange={(e) => buscarCep(e.target.value)} />
          <button type="button" className="link-btn" style={{ alignSelf: "flex-start" }} onClick={usarGps} disabled={buscando}>
            {local.precisao === "gps" ? "Usando sua localização" : "Usar minha localização"}
          </button>
        </label>
        <label className="campo">
          {rotuloBairro}
          <input required maxLength={60} value={local.bairro} placeholder={buscando ? "Procurando…" : ""}
            onChange={(e) => setLocal({ ...local, bairro: e.target.value })} />
          {local.cidade && <span className="achado"><b>{local.cidade}{local.uf ? ` · ${local.uf}` : ""}</b>{local.ponto ? " · ponto no mapa ok" : ""}</span>}
        </label>
      </div>
      {aviso && <p className="aviso info" role="status">{aviso}</p>}
    </>
  );
}
