import { ErroApi } from "@bikinho/api-client";

export function mensagemDeErro(e: unknown): string {
  if (e instanceof ErroApi) return e.message;
  if (e instanceof Error) return e.message;
  return "Algo deu errado. Tente de novo.";
}

export function AvisoErro({ erro }: { erro: unknown }) {
  if (!erro) return null;
  return <div className="aviso erro" role="alert">{mensagemDeErro(erro)}</div>;
}
