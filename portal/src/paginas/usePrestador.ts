import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, dados } from "../api";

export function usePerfilPrestador() {
  return useQuery({ queryKey: ["prestador"], queryFn: () => dados(api.GET("/api/v1/prestadores/me")) });
}

export function useSalvarArea() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (a: { lat: number; lng: number; raioKm: number; bairro?: string; cidade?: string }) =>
      dados(api.PUT("/api/v1/prestadores/me/area", { body: a })),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ["prestador"] }); qc.invalidateQueries({ queryKey: ["bicos"] }); },
  });
}

/**
 * Salva as profissões a cada toque, com a tela já atualizada (otimista). As chamadas rodam uma de cada vez (scope),
 * então a última lista enviada é a que fica. Se falhar, volta ao que estava salvo.
 */
export function useSalvarProfissoes() {
  const qc = useQueryClient();
  return useMutation({
    scope: { id: "profissoes" },
    mutationFn: (profissoes: string[]) => dados(api.PUT("/api/v1/prestadores/me/profissoes", { body: { profissoes } })),
    onMutate: async (profissoes: string[]) => {
      await qc.cancelQueries({ queryKey: ["prestador"] });
      const antes = qc.getQueryData<{ profissoes?: string[] }>(["prestador"]);
      qc.setQueryData(["prestador"], (d: object | undefined) => (d ? { ...d, profissoes } : d));
      return { antes };
    },
    onError: (_e, _v, ctx) => { if (ctx?.antes) qc.setQueryData(["prestador"], ctx.antes); },
    onSettled: () => { qc.invalidateQueries({ queryKey: ["prestador"] }); qc.invalidateQueries({ queryKey: ["bicos"] }); },
  });
}
