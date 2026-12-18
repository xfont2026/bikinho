import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import * as Location from "expo-location";
import { api, dados } from "./api";

export function usePerfilPrestador() {
  return useQuery({ queryKey: ["prestador"], queryFn: () => dados(api.GET("/api/v1/prestadores/me")) });
}

export function useCategorias() {
  return useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")), staleTime: 5 * 60_000 });
}

export function useMeusBicos() {
  return useQuery({
    queryKey: ["bicos", "meus"],
    queryFn: () => dados(api.GET("/api/v1/bicos/meus", { params: { query: { limite: 100 } } })),
  });
}

export function useSalvarArea() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (a: { lat: number; lng: number; raioKm: number; bairro?: string; cidade?: string }) =>
      dados(api.PUT("/api/v1/prestadores/me/area", { body: a })),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ["prestador"] }); qc.invalidateQueries({ queryKey: ["bicos"] }); },
  });
}

/** CEP → rua, bairro, cidade e ponto no mapa (API: ViaCEP + geocoder). */
export function buscarCep(cep: string) {
  return dados(api.GET("/api/v1/enderecos/cep/{cep}", { params: { path: { cep } } }));
}

/**
 * Posição atual do aparelho, com bairro e cidade perguntados à API (vazios se ela não souber), ou nulo se a permissão
 * for negada.
 */
export async function posicaoAtual(): Promise<{ lat: number; lng: number; bairro?: string; cidade?: string } | null> {
  const { granted } = await Location.requestForegroundPermissionsAsync();
  if (!granted) return null;
  const p = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced });
  const lat = p.coords.latitude, lng = p.coords.longitude;
  const local = await dados(api.GET("/api/v1/enderecos/reverso", { params: { query: { lat, lng } } })).catch(() => null);
  return { lat, lng, bairro: local?.bairro ?? undefined, cidade: local?.cidade ?? undefined };
}

/** Catálogo público de profissões por grupo. Muda pouco. */
export function useProfissoes() {
  return useQuery({ queryKey: ["profissoes"], queryFn: () => dados(api.GET("/api/v1/profissoes")), staleTime: 10 * 60_000 });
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
