import type { ReactNode } from "react";

export function Vazio({ children, acao }: { children: ReactNode; acao?: ReactNode }) {
  return (
    <div className="vazio">
      <p>{children}</p>
      {acao}
    </div>
  );
}

export function Carregando() {
  return <p className="carregando">Carregando…</p>;
}
