/** Ícones de traço (24×24) usados na página inicial. */
const TRACOS = {
  seta: "M5 12h14M13 6l6 6-6 6",
  diagonal: "M7 17 17 7M8 7h9v9",
  asterisco: "M12 4v16M5.1 8l13.8 8M5.1 16l13.8-8",
  grade: "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z",
  pessoas: "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2 21c0-4 3-6 7-6s7 2 7 6M17 11a3 3 0 1 0 0-6M19 15c2 .6 3 2.4 3 5",
  sair: "M15 4h4v16h-4M10 8l-4 4 4 4M6 12h10",
  menu: "M4 6h16M4 12h16M4 18h16",
  fechar: "M6 6l12 12M18 6 6 18",
  ajuda: "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM9.5 9a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .9-1 1.6V14M12 17.5v.01",
  mais: "M12 5v14M5 12h14",
  pino: "M12 21s7-6.1 7-11.5A7 7 0 0 0 5 9.5C5 14.9 12 21 12 21zM12 12a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z",
  check: "M5 12.5l4.5 4.5L19 7.5",
  checkCirculo: "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM8.5 12.2l2.4 2.4 4.8-4.8",
  aperto: "M11 17l2 2a1.4 1.4 0 0 0 2-2M13 15l2.5 2.5a1.4 1.4 0 0 0 2-2l-3-3M10.5 9.5 12 8a2.8 2.8 0 0 1 4 0l5 5M3 12l5.5-5.5a2.8 2.8 0 0 1 4 0l.5.5M3 12l6 6a1.4 1.4 0 0 0 2-2",
  celular: "M7 2.5h10a1.5 1.5 0 0 1 1.5 1.5v16a1.5 1.5 0 0 1-1.5 1.5H7A1.5 1.5 0 0 1 5.5 20V4A1.5 1.5 0 0 1 7 2.5zM11 18h2",
  cadeado: "M6 10.5h12a1 1 0 0 1 1 1V20a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-8.5a1 1 0 0 1 1-1zM8 10.5V7a4 4 0 0 1 8 0v3.5M12 15v2",
  prancheta: "M9 3.5h6v3H9zM15 5h2.5A1.5 1.5 0 0 1 19 6.5v13a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 19.5v-13A1.5 1.5 0 0 1 6.5 5H9M9 13h6M9 16.5h4",
  pessoaOk: "M9.5 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2.5 21c0-4 3-6.5 7-6.5 1.4 0 2.6.3 3.6.8M15.5 18l2 2 4-4",
  martelo: "M14 7.5l-9.5 9.5a2 2 0 0 0 2.8 2.8l9.5-9.5M12.5 6l3-3 5.5 5.5-3 3z",
  carteira: "M4 7.5h15.5A1.5 1.5 0 0 1 21 9v10a1.5 1.5 0 0 1-1.5 1.5h-14A1.5 1.5 0 0 1 4 19zM4 7.5 16 4v3.5M16 14h2",
  brilho: "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z",
  chave: "M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z",
  caixa: "M21 8l-9-5-9 5v8l9 5 9-5zM3 8l9 5 9-5M12 13v8M7.5 5.5l9 5",
  livro: "M12 6.5C10 5 7.5 4.5 3 4.5V18c4.5 0 7 .5 9 2 2-1.5 4.5-2 9-2V4.5c-4.5 0-7 .5-9 2zM12 6.5V20",
  pata: "M6 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM10 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM14 7a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM18 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM8 16c0-3 2-5 4-5s4 2 4 5-2 3-4 3-4 0-4-3z",
  folha: "M11 20c-4 0-7-3-7-7 0-6 6-9 16-9 0 10-3 16-9 16zM4 20c3-5 6-8 10-10",
  escudo: "M12 21s-7.5-3-7.5-9.5V5.5L12 3l7.5 2.5v6C19.5 18 12 21 12 21zM8.8 12l2.2 2.2 4.2-4.4",
} as const;

export type NomeIcone = keyof typeof TRACOS;

export function Icone({ nome, tamanho = 20 }: { nome: NomeIcone; tamanho?: number }) {
  return (
    <svg className="ic" viewBox="0 0 24 24" width={tamanho} height={tamanho} aria-hidden="true"
      fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d={TRACOS[nome]} />
    </svg>
  );
}
