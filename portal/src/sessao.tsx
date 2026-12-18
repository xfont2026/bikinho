import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { Me } from "@bikinho/api-client";
import { api, aoMudarToken, dados, definirToken, renovarSessao } from "./api";

interface Sessao {
  carregando: boolean;
  me: Me | null;
  /** A sessão caiu sozinha (refresh vencido ou revogado), sem a pessoa clicar em "Sair". */
  expirou: boolean;
  entrar: (telefone: string, codigo: string) => Promise<Me>;
  atualizarMe: () => Promise<Me | null>;
  sair: () => Promise<void>;
}

const Ctx = createContext<Sessao | null>(null);

export function ProvedorSessao({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [me, setMe] = useState<Me | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [expirou, setExpirou] = useState(false);
  const meRef = useRef<Me | null>(null);
  const saindo = useRef(false);
  useEffect(() => { meRef.current = me; }, [me]);

  const atualizarMe = useCallback(async () => {
    try {
      const m = await dados(api.GET("/api/v1/me"));
      setMe(m);
      return m;
    } catch {
      setMe(null);
      return null;
    }
  }, []);

  // Ao abrir o portal, tenta recuperar a sessão pelo cookie de refresh.
  useEffect(() => {
    renovarSessao().then((t) => (t ? atualizarMe() : null)).finally(() => setCarregando(false));
    return aoMudarToken((t) => {
      if (t) return;
      if (meRef.current && !saindo.current) setExpirou(true);
      setMe(null);
    });
  }, [atualizarMe]);

  const entrar = useCallback(async (telefone: string, codigo: string) => {
    const r = await dados(api.POST("/api/v1/auth/token", { body: { telefone, codigo } }));
    definirToken(r.accessToken ?? null);
    const m = await atualizarMe();
    if (!m) throw new Error("Não foi possível carregar sua conta.");
    setExpirou(false);
    return m;
  }, [atualizarMe]);

  const sair = useCallback(async () => {
    saindo.current = true;
    await api.POST("/api/v1/auth/logout", { body: {} }).catch(() => undefined);
    definirToken(null);
    saindo.current = false;
    setExpirou(false);
    qc.clear();
  }, [qc]);

  return <Ctx.Provider value={{ carregando, me, expirou, entrar, atualizarMe, sair }}>{children}</Ctx.Provider>;
}

export function useSessao() {
  const s = useContext(Ctx);
  if (!s) throw new Error("useSessao fora do ProvedorSessao");
  return s;
}
