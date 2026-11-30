import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { Me } from "@bikinho/api-client";
import { aoMudarToken, api, dados, encerrarSessao, guardarSessao, renovarSessao } from "./api";
import { esquecerAparelho } from "./notificacoes";

interface Sessao {
  carregando: boolean;
  me: Me | null;
  entrar: (telefone: string, codigo: string) => Promise<Me>;
  atualizarMe: () => Promise<Me | null>;
  sair: () => Promise<void>;
}

const Ctx = createContext<Sessao | null>(null);

export function ProvedorSessao({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [me, setMe] = useState<Me | null>(null);
  const [carregando, setCarregando] = useState(true);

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

  // Ao abrir o app, recupera a sessão com o refresh token guardado no aparelho.
  useEffect(() => {
    renovarSessao().then((t) => (t ? atualizarMe() : null)).finally(() => setCarregando(false));
    return aoMudarToken((t) => { if (!t) setMe(null); });
  }, [atualizarMe]);

  const entrar = useCallback(async (telefone: string, codigo: string) => {
    await guardarSessao(await dados(api.POST("/api/v1/auth/token", { body: { telefone, codigo } })));
    const m = await atualizarMe();
    if (!m) throw new Error("Não foi possível carregar sua conta.");
    return m;
  }, [atualizarMe]);

  const sair = useCallback(async () => {
    await esquecerAparelho(); // ainda com a sessão válida, para a API saber de quem é o token
    await encerrarSessao();
    qc.clear();
  }, [qc]);

  return <Ctx.Provider value={{ carregando, me, entrar, atualizarMe, sair }}>{children}</Ctx.Provider>;
}

export function useSessao() {
  const s = useContext(Ctx);
  if (!s) throw new Error("useSessao fora do ProvedorSessao");
  return s;
}
