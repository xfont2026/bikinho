/**
 * Centro aproximado de bairros de São Paulo, para o piloto. Substitui a geocodificação por CEP até ela
 * ser escolhida; o "usar minha localização" do navegador dá a coordenada real.
 */
export const BAIRROS: Record<string, [number, number]> = {
  "Butantã": [-23.571, -46.708],
  "Ipiranga": [-23.589, -46.607],
  "Itaim Bibi": [-23.585, -46.676],
  "Jabaquara": [-23.646, -46.641],
  "Lapa": [-23.527, -46.704],
  "Liberdade": [-23.558, -46.635],
  "Moema": [-23.601, -46.662],
  "Mooca": [-23.559, -46.599],
  "Morumbi": [-23.599, -46.72],
  "Penha": [-23.526, -46.544],
  "Perdizes": [-23.536, -46.677],
  "Pinheiros": [-23.567, -46.693],
  "Santana": [-23.502, -46.625],
  "Santo Amaro": [-23.654, -46.709],
  "Saúde": [-23.618, -46.639],
  "Sé (Centro)": [-23.55, -46.634],
  "Tatuapé": [-23.54, -46.576],
  "Vila Mariana": [-23.589, -46.634],
};

export const NOMES_BAIRROS = Object.keys(BAIRROS);

export function bairroMaisProximo(lat: number, lng: number): string {
  let melhor = NOMES_BAIRROS[0];
  let d = Infinity;
  for (const [nome, [a, b]] of Object.entries(BAIRROS)) {
    const x = (a - lat) ** 2 + (b - lng) ** 2;
    if (x < d) { d = x; melhor = nome; }
  }
  return melhor;
}
