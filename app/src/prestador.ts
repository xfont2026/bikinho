import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import * as Location from "expo-location";
import { api, dados } from "./api";
import { bairroMaisProximo } from "./bairros";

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

/** Posição atual do aparelho e o bairro de referência mais próximo, ou nulo se a permissão for negada. */
export async function posicaoAtual(): Promise<{ lat: number; lng: number; bairro: string } | null> {
  const { granted } = await Location.requestForegroundPermissionsAsync();
  if (!granted) return null;
  const p = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced });
  return { lat: p.coords.latitude, lng: p.coords.longitude, bairro: bairroMaisProximo(p.coords.latitude, p.coords.longitude) };
}
