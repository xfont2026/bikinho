/** Ícone de traço de cada categoria (24×24). Categoria nova sem desenho usa o genérico. */
const TRACOS: Record<string, string> = {
  limpeza: "M4 21l6-6M14 4l6 6-8 8-6-6z",
  reparos: "M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z",
  eletrica: "M9 18h6M10 21h4M12 3a6 6 0 0 0-4 10.5c.7.7 1 1.5 1 2.5h6c0-1 .3-1.8 1-2.5A6 6 0 0 0 12 3z",
  hidraulica: "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11zM9.5 15a2.5 2.5 0 0 0 2.5 2.5",
  pintura: "M4 4h13v5H4zM17 6.5h3v5l-8 1.5V16M10.5 16h3v5h-3z",
  obras: "M3 3h8v8H3zM13 3h8v8h-8zM3 13h8v8H3zM13 13h8v8h-8z",
  montagem: "M4 20h16M6 20V9l6-5 6 5v11M10 20v-6h4v6",
  jardim: "M12 21V11M12 11c0-4 3-7 7-7 0 4-3 7-7 7zM12 14c0-3-2-5-6-5 0 3 2 5 6 5z",
  mudanca: "M3 17h13l3-5h2v5h-2M7 20a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM17 20a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM3 6h10v11",
  pets: "M6 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM10 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM14 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM18 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM8 16c0-3 2-5 4-5s4 2 4 5-2 3-4 3-4 0-4-3z",
  pessoas: "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2 21c0-4 3-6 7-6s7 2 7 6M17 11a3 3 0 1 0 0-6M19 15c2 .6 3 2.4 3 5",
  aulas: "M2 9l10-5 10 5-10 5zM6 11v5c0 1.5 3 3 6 3s6-1.5 6-3v-5M22 9v6",
  tecnologia: "M4 5h16v11H4zM2 20h20M10 16v4M14 16v4",
  beleza: "M6 3v8a6 6 0 0 0 12 0V3M6 7h12M12 17v4M8 21h8",
  eventos: "M5 21l3-12 8 8zM14 4l1 3M19 5l-2 2M20 10l-3 1M11 3v2",
  recados: "M21 8l-9-5-9 5v8l9 5 9-5zM3 8l9 5 9-5M12 13v8",
  outros: "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 8v4l3 2",
  "foto-video": "M3 8h4l2-3h6l2 3h4v12H3zM12 17a4 4 0 1 0 0-8 4 4 0 0 0 0 8z",
  transporte: "M5 16l1.5-6h11L19 16M4 16h16v3H4zM7 19v2M17 19v2M8 13h.01M16 13h.01",
  digital: "M8 8l-4 4 4 4M16 8l4 4-4 4M14 5l-4 14",
  costura: "M6 3l12 18M18 3 6 21M4 8a2 2 0 1 0 4 0 2 2 0 0 0-4 0M16 8a2 2 0 1 0 4 0 2 2 0 0 0-4 0",
  apoio: "M4 8h16v12H4zM9 8V5h6v3M4 13h16",
};

export function IconeCategoria({ id }: { id?: string }) {
  return (
    <span className="icone" aria-hidden="true">
      <svg viewBox="0 0 24 24"><path d={TRACOS[id ?? ""] ?? TRACOS.outros} /></svg>
    </span>
  );
}
