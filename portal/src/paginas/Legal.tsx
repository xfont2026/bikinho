import type { ReactNode } from "react";
import { Link, useLocation } from "react-router";
import { Marca } from "../componentes/Marca";

/*
 * Termos de uso e política de privacidade. RASCUNHO: revisar com advogado antes do lançamento e preencher os dados
 * da empresa abaixo. Ao mudar o texto de forma relevante, suba também bikinho.termos-versao na API.
 */
const EMPRESA = {
  razaoSocial: "WLFS SERVICOS EM TECNOLOGIA DA INFORMACAO LTDA",
  cnpj: "15.486.295/0001-25",
  emailPrivacidade: "contato@bikinho.com.br",
  foro: "São Paulo/SP",
  versao: "4 de dezembro de 2026",
};

export function Legal() {
  const { pathname } = useLocation();
  const privacidade = pathname.startsWith("/privacidade");
  return (
    <main className="legal">
      <header className="legal-topo">
        <Link to="/" aria-label="Início"><Marca /></Link>
        <nav aria-label="Documentos">
          <Link to="/termos" aria-current={!privacidade ? "page" : undefined}>Termos de uso</Link>
          <Link to="/privacidade" aria-current={privacidade ? "page" : undefined}>Privacidade</Link>
        </nav>
      </header>
      <article>{privacidade ? <Privacidade /> : <Termos />}</article>
    </main>
  );
}

function Doc({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <>
      <h1>{titulo}</h1>
      <p className="sub">Versão de {EMPRESA.versao}. {EMPRESA.razaoSocial}, CNPJ {EMPRESA.cnpj}. Suporte e privacidade: {EMPRESA.emailPrivacidade}.</p>
      {children}
    </>
  );
}

function Termos() {
  return (
    <Doc titulo="Termos de uso">
      <h2>1. O que é o Bikinho</h2>
      <p>
        O Bikinho é uma plataforma que aproxima quem precisa de um serviço rápido no bairro (o <b>contratante</b>) de quem
        faz esse serviço (o <b>prestador</b>). O Bikinho não presta os serviços e não é empregador dos prestadores: cada
        bico é um acordo entre contratante e prestador, e o Bikinho intermedeia o contato e o pagamento.
      </p>
      <h2>2. Conta</h2>
      <p>
        Para usar é preciso ter 18 anos ou mais e um celular brasileiro, que recebe o código de acesso por SMS. Você é
        responsável pelas informações que cadastra e por manter o acesso ao seu celular. Uma pessoa pode ter uma conta.
      </p>
      <h2>3. Como funciona um bico</h2>
      <ol>
        <li>O contratante publica o bico com descrição, local aproximado, data e valor estimado.</li>
        <li>Um prestador cujo raio de atendimento alcança o local aceita o bico.</li>
        <li>O contratante paga por Pix. O valor fica retido pelo provedor de pagamento, não com o prestador.</li>
        <li>Só depois do pagamento o prestador vê o endereço completo e o contato do contratante.</li>
        <li>O prestador faz o serviço e marca como concluído; o contratante confirma e avalia. Sem resposta em 48 horas, a confirmação é automática.</li>
        <li>Com a confirmação, o pagamento é liberado ao prestador, já descontada a comissão.</li>
      </ol>
      <h2>4. Valores e taxas</h2>
      <p>
        O contratante paga o valor do bico mais uma taxa de serviço; o prestador recebe o valor do bico menos a comissão
        da plataforma. Os percentuais aparecem antes de publicar e de aceitar cada bico e ficam fixos para aquele bico.
        Os pagamentos são processados pelo Mercado Pago, e o prestador precisa conectar uma conta para receber.
      </p>
      <h2>5. Cancelamento e estorno</h2>
      <p>
        Antes do pagamento, o contratante pode cancelar o bico e o prestador pode desistir. Depois do pagamento, o
        cancelamento é feito pelo suporte, que devolve o valor ao contratante quando o serviço não for prestado.
        Pagamentos feitos depois de o bico ser cancelado ou de o prazo vencer são devolvidos automaticamente.
      </p>
      <h2>6. Regras de convivência</h2>
      <ul>
        <li>Não publique serviços ilegais, perigosos ou que exijam habilitação que o prestador não tenha.</li>
        <li>Não combine pagamento por fora para fugir da plataforma; isso tira a proteção do pagamento retido.</li>
        <li>Trate a outra parte com respeito; assédio, discriminação ou fraude levam ao bloqueio da conta.</li>
        <li>Avaliações devem ser verdadeiras e sobre o serviço prestado.</li>
      </ul>
      <h2>7. Responsabilidades</h2>
      <p>
        O prestador responde pela qualidade e pela segurança do serviço que realiza; o contratante, pelas informações do
        bico e pelo acesso ao local. O Bikinho responde pelo funcionamento da plataforma e pelo tratamento dos seus dados,
        nos termos da lei, e pode suspender contas que violem estes termos.
      </p>
      <h2>8. Mudanças e contato</h2>
      <p>
        Podemos atualizar estes termos; mudanças relevantes serão avisadas no app e no portal antes de valer. Dúvidas:
        {" "}{EMPRESA.emailPrivacidade}. Fica eleito o foro de {EMPRESA.foro}, sem prejuízo do foro do consumidor.
      </p>
    </Doc>
  );
}

function Privacidade() {
  return (
    <Doc titulo="Política de privacidade">
      <p>
        Esta política explica quais dados pessoais o Bikinho trata, por quê e quais são os seus direitos, conforme a Lei
        Geral de Proteção de Dados (Lei 13.709/2018). O controlador é {EMPRESA.razaoSocial}.
      </p>
      <h2>1. Dados que tratamos</h2>
      <ul>
        <li><b>Conta:</b> celular, nome e, se você informar, e-mail.</li>
        <li><b>Prestador:</b> ponto de partida e raio de atendimento, habilidades, avaliações recebidas e a conta do Mercado Pago conectada (guardamos só o identificador e as credenciais de acesso, cifradas).</li>
        <li><b>Bicos:</b> descrição, local, endereço, data, valores, histórico de status e avaliações.</li>
        <li><b>Pagamentos:</b> valores e situação. Dados do Pix e bancários ficam com o Mercado Pago, não com o Bikinho.</li>
        <li><b>Uso e segurança:</b> endereço IP e horário dos pedidos de código de acesso, e o identificador do celular para os avisos (push), se você ativar.</li>
      </ul>
      <h2>2. Para que usamos</h2>
      <ul>
        <li>Criar e manter sua conta e o login por SMS (execução de contrato).</li>
        <li>Mostrar bicos no raio do prestador e avisar sobre bicos novos (execução de contrato).</li>
        <li>Processar, reter, liberar e estornar pagamentos, e guardar registros financeiros (execução de contrato e obrigação legal).</li>
        <li>Prevenir fraude e abuso, como limites de envio de SMS (legítimo interesse e segurança).</li>
      </ul>
      <p>Não vendemos dados pessoais e não usamos seus dados para publicidade de terceiros.</p>
      <h2>3. Quem vê o quê</h2>
      <p>
        Antes do pagamento, o prestador vê só o bairro, a distância e a descrição do bico. O endereço completo e o
        telefone do contratante, e o telefone do prestador, só aparecem para a outra parte depois que o bico é pago.
      </p>
      <h2>4. Com quem compartilhamos</h2>
      <ul>
        <li><b>Mercado Pago:</b> pagamentos, retenção e repasse.</li>
        <li><b>Twilio:</b> envio do SMS com o código de acesso.</li>
        <li><b>Expo, Google e Apple:</b> entrega dos avisos no celular.</li>
        <li><b>Provedores de hospedagem:</b> servidores e banco de dados.</li>
      </ul>
      <p>Alguns desses provedores ficam fora do Brasil; a transferência segue as garantias da LGPD.</p>
      <h2>5. Por quanto tempo guardamos</h2>
      <ul>
        <li>Códigos de acesso por SMS: até 2 dias.</li>
        <li>Dados da conta: enquanto ela existir.</li>
        <li>Bicos, pagamentos e registros de acesso: pelo prazo exigido em lei (por exemplo, obrigações fiscais), mesmo depois da exclusão da conta, mas sem o seu nome, telefone, e-mail ou endereço.</li>
      </ul>
      <h2>6. Seus direitos</h2>
      <p>
        Você pode confirmar e acessar seus dados, corrigir, pedir a exclusão, revogar o consentimento e saber com quem
        compartilhamos. No portal e no app, em <b>Conta</b> ou <b>Perfil</b>, você <b>baixa uma cópia dos seus dados</b> e{" "}
        <b>exclui a conta</b> sozinho. Para o resto, escreva para {EMPRESA.emailPrivacidade}.
      </p>
      <h2>7. Segurança</h2>
      <p>
        Usamos conexão cifrada (HTTPS), códigos de acesso de uso único, sessões que expiram, credenciais de pagamento
        cifradas e limites contra tentativas em massa. Se houver um incidente que possa trazer risco a você, avisaremos
        você e a ANPD.
      </p>
      <h2>8. Menores de idade</h2>
      <p>O Bikinho é só para maiores de 18 anos.</p>
      <h2>9. Encarregado (DPO) e mudanças</h2>
      <p>
        Contato do encarregado: {EMPRESA.emailPrivacidade}. Mudanças relevantes nesta política serão avisadas no app e no
        portal.
      </p>
    </Doc>
  );
}
