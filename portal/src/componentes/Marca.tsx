/**
 * Passarinho do bikinho. No fundo claro: corpo azul, asa limão. No fundo escuro (escuro): corpo limão, asa azul.
 * O bico é sempre coral.
 */
export function Passarinho({ tamanho = 36, escuro = false }: { tamanho?: number; escuro?: boolean }) {
  return (
    <svg className={`passarinho${escuro ? " escuro" : ""}`} viewBox="0 0 52 48" width={tamanho} height={tamanho * (48 / 52)} fill="none" aria-hidden="true">
      <path d="M14.2 22.2 5.4 17.8c-.5 7.4 2.3 12.5 8.5 15.1" fill="currentColor" />
      <path d="M12.8 29.4c0-10.1 6.9-17.6 16.2-17.6 5.6 0 9.6 2.3 12 6.5l6.2 2.8-5.9 3.2c-1.8 8-7.5 12.9-16.2 12.9-7.8 0-12.3-2.9-12.3-7.8Z" fill="currentColor" />
      <path className="asa" d="M20.1 28.1c2.7-5 7.3-6.4 12.4-4.3-1.3 6-5.3 8.5-11.9 7.5" />
      <path d="m40.4 18.7 7 2.4-6.5 3.3" fill="var(--or)" />
      <circle className="olho" cx="34.8" cy="18.1" r="1.65" />
      <path d="M22.2 36.2v4.1m7-4.1v4.1" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" />
    </svg>
  );
}

/** Logo: passarinho + "bikinho." Use escura sobre fundo escuro (topo do site, barra da conta). */
export function Marca({ tamanho = 36, href = "/", escura = false }: { tamanho?: number; href?: string; escura?: boolean }) {
  return (
    <a href={href} className={`marca${escura ? " escura" : ""}`} aria-label="bikinho, página inicial">
      <Passarinho tamanho={tamanho} escuro={escura} />
      <span>bikinho<i>.</i></span>
    </a>
  );
}
