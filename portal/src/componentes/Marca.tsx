/** Passarinho do bikinho: silhueta em tinta, só o bico em laranja. */
export function Passarinho({ tamanho = 28, cor = "#1d1c1a" }: { tamanho?: number; cor?: string }) {
  return (
    <svg viewBox="0 0 64 52" width={tamanho} height={tamanho * 0.8125} aria-hidden="true">
      <path d="M8 30C8 16 18 8 30 8c9 0 15 5 17 12l-6 6c0 11-9 18-21 18H6c3-3 2-8 2-14z" fill={cor} />
      <path d="M47 20l14 4-14 6z" fill="#c4470f" />
      <circle cx="36" cy="19" r="2.6" fill="#fff" />
      <path d="M20 44v6M28 44v6" stroke={cor} strokeWidth="3" strokeLinecap="round" />
    </svg>
  );
}

export function Marca({ tamanho = 28 }: { tamanho?: number }) {
  return (
    <a href="/" className="marca" aria-label="bikinho, página inicial">
      <Passarinho tamanho={tamanho} />
      <span>bikinho</span>
    </a>
  );
}
