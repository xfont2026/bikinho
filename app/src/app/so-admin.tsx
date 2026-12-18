import { Botao, T, Tela } from "@/componentes/ui";
import { useSessao } from "@/sessao";

/** Admin usa o portal; o app é de quem faz e de quem contrata bicos. */
export default function SoAdmin() {
  const { me, sair } = useSessao();
  return (
    <Tela titulo="Administração é no portal">
      <T>Olá, {me?.nome}. Contas de administração cuidam de taxas, categorias, contestações e usuários no portal do bikinho, no navegador.</T>
      <Botao titulo="Sair" tipo="contorno" onPress={() => sair()} />
    </Tela>
  );
}
