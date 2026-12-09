import { Botao, T, Tela } from "@/componentes/ui";
import { useSessao } from "@/sessao";

/** Contratantes e admins usam o portal; o app é só do prestador. */
export default function SoPrestador() {
  const { me, sair } = useSessao();
  return (
    <Tela titulo="Este app é para quem faz bicos">
      <T>
        Olá, {me?.nome}. Sua conta é de {me?.tipo === "ADMIN" ? "administração" : "contratante"}: para publicar bicos e acompanhar
        pagamentos, use o portal do bikinho no navegador.
      </T>
      <Botao titulo="Sair" tipo="contorno" onPress={() => sair()} />
    </Tela>
  );
}
