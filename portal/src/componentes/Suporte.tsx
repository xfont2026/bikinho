import type { ReactNode } from "react";

/** Canal único de suporte: aparece no rodapé, na página inicial, dentro da conta e nos termos. */
export const EMAIL_SUPORTE = "contato@bikinho.com.br";

export function LinkSuporte({ assunto = "Ajuda com o Bikinho", className, children }: { assunto?: string; className?: string; children?: ReactNode }) {
  return <a className={className} href={`mailto:${EMAIL_SUPORTE}?subject=${encodeURIComponent(assunto)}`}>{children ?? EMAIL_SUPORTE}</a>;
}
