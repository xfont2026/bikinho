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
