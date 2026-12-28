import { useState, type FormEvent, type ReactNode, type RefObject } from "react";
import { Link, useNavigate } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { normalizar, useProfissoes } from "../componentes/Profissoes";
import { Icone, type NomeIcone } from "../componentes/Icone";
import { Marca } from "../componentes/Marca";
import { LinkSuporte } from "../componentes/Suporte";
import { useSessao } from "../sessao";
import fotoHeroi from "../imagens/bikinho-home-hero.jpg";
import fotoLimpeza from "../imagens/bikinho-home-limpeza.jpg";
import fotoEletrica from "../imagens/bikinho-home-eletrica.jpg";
import fotoMontagem from "../imagens/bikinho-home-montagem.jpg";
import fotoJardinagem from "../imagens/bikinho-home-jardinagem.jpg";

/** Fotos ilustrativas (geradas por IA): o rodapé avisa. Trocar por fotos reais do piloto, com autorização. */
const DESTAQUES = [
  { titulo: "Limpeza", foto: fotoLimpeza, alt: "Profissional de limpeza passando pano em uma bancada de cozinha" },
  { titulo: "Elétrica", foto: fotoEletrica, alt: "Eletricista trabalhando em um quadro de energia residencial" },
  { titulo: "Montagem", foto: fotoMontagem, alt: "Montador fixando a lateral de um guarda-roupa com uma parafusadeira" },
  { titulo: "Jardinagem", foto: fotoJardinagem, alt: "Jardineiro podando um arbusto florido em um quintal" },
];

type Passo = { icone: NomeIcone; titulo: string; texto: string };

const COMO_FUNCIONA: Passo[] = [
  { icone: "celular", titulo: "Cadastro", texto: "Entre pelo celular com um código, sem senha. Prestador marca as profissões que faz." },
  { icone: "prancheta", titulo: "Contratação", texto: "Publique ou encontre um serviço da sua região. O preço aparece antes de publicar." },
  { icone: "carteira", titulo: "Pagamento", texto: "O Pix fica guardado e só é liberado ao profissional depois que você confirma o serviço." },
];

const CONFIANCA: Passo[] = [
  { icone: "pessoaOk", titulo: "Perfis completos", texto: "Profissões, fotos de trabalhos e avaliações visíveis antes de pagar." },
  { icone: "cadeado", titulo: "Dados pessoais protegidos", texto: "Telefone e endereço só aparecem para as partes depois do pagamento." },
  { icone: "checkCirculo", titulo: "Identidade verificada — em implantação", texto: "O selo de verificação aparecerá nos perfis quando a conferência de documentos estiver ativa." },
];

type Papel = "PRESTADOR" | "FORNECEDOR";
const CHAVE_PAPEL = "bikinho.papel";

function lembrarPapel(p: Papel) {
  try { sessionStorage.setItem(CHAVE_PAPEL, p); } catch { /* navegação privada: o cadastro pergunta de novo */ }
}

/** Papel escolhido na página inicial ("Quero oferecer serviços" ou "Quero contratar"), para já vir marcado no cadastro. */
export function papelEscolhido(): Papel | null {
  try {
    const p = sessionStorage.getItem(CHAVE_PAPEL);
    return p === "PRESTADOR" || p === "FORNECEDOR" ? p : null;
  } catch { return null; }
}

/** Cabeçalho e rodapé das páginas públicas, como no protótipo (topo escuro, rodapé escuro). */
function Casca({ children }: { children: ReactNode }) {
  return (
    <div className="lp">
      <header className="lp-topo">
        <div className="lp-faixa lp-topo-linha">
          <Marca href="/" escura />
          <nav aria-label="Navegação principal">
            <a href="/#como-funciona">Como funciona</a>
            <a href="/#servicos">Serviços</a>
            <a href="/#seguranca">Segurança</a>
          </nav>
          <Link to="/entrar" className="lp-btn-entrar">Entrar <Icone nome="diagonal" tamanho={16} /></Link>
        </div>
      </header>
      <main>{children}</main>
      <footer className="lp-rodape">
        <div className="lp-faixa lp-rodape-cima">
          <div className="lp-rodape-marca">
            <Marca href="/" escura />
            <p>Faz um Bikinho.</p>
            <SeloAppStore />
          </div>
          <Redes />
        </div>
        <div className="lp-faixa lp-rodape-linha">
          <p><span>Fotos da página inicial são ilustrativas.</span></p>
          <nav aria-label="Rodapé">
            <Link to="/entrar" onClick={() => lembrarPapel("PRESTADOR")}>Oferecer serviços</Link>
            <LinkSuporte>Suporte</LinkSuporte>
            <a href="/termos">Termos de uso</a>
            <a href="/privacidade">Privacidade</a>
          </nav>
        </div>
      </footer>
    </div>
  );
}

const URL_APP_STORE = "https://apps.apple.com/br/app/bikinho/id6851182083";
const URL_INSTAGRAM = "https://www.instagram.com/bikinho.br/";

/** Selo preto da App Store (banner e rodapé). */
function SeloAppStore() {
  return (
    <a className="lp-loja" href={URL_APP_STORE} target="_blank" rel="noopener noreferrer">
      <svg viewBox="0 0 24 24" width={30} height={30} fill="currentColor" aria-hidden="true">
        <path d="M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701" />
      </svg>
      <span>Baixar na <b>App Store</b></span>
    </a>
  );
}

/** Redes sociais do rodapé. O Facebook entra aqui quando houver o link oficial. */
function Redes() {
  return (
    <div className="lp-redes">
      <h2>Acompanhe o Bikinho</h2>
      <a href={URL_INSTAGRAM} target="_blank" rel="noopener noreferrer">
        <svg viewBox="0 0 24 24" width={22} height={22} fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" aria-hidden="true">
          <rect x="2.5" y="2.5" width="19" height="19" rx="5" /><circle cx="12" cy="12" r="4.2" /><path d="M17.3 6.7h.01" />
        </svg>
        <span><b>Instagram</b> @bikinho.br</span>
        <Icone nome="diagonal" tamanho={16} />
      </a>
    </div>
  );
}

/** Página inicial para quem não entrou. */
export function Entrada() {
  const navegar = useNavigate();
  const [catalogo, setCatalogo] = useState(false);
  const ir = (papel?: Papel) => () => { if (papel) lembrarPapel(papel); navegar("/entrar"); };

  return (
    <Casca>
      <section className="lp-heroi">
        <div className="lp-heroi-texto">
          <p className="lp-selo"><Icone nome="pino" tamanho={16} /> A plataforma de serviços do seu bairro</p>
          <h1 className="lp-titulo">Precisou?<br />Faz um<br /><em>Bikinho<i>.</i></em></h1>
          <p className="lp-texto">Encontre quem resolve seu problema ou transforme suas habilidades em dinheiro.</p>
          <div className="lp-acoes">
            <button type="button" className="lp-btn lima" onClick={ir("PRESTADOR")}>
              Quero ganhar dinheiro <Icone nome="seta" tamanho={18} />
            </button>
            <button type="button" className="lp-btn azul" onClick={ir("FORNECEDOR")}>
              Quero contratar <Icone nome="seta" tamanho={18} />
            </button>
          </div>
          <div className="lp-app">
            <SeloAppStore />
            <p><b>Leve o Bikinho com você.</b> Disponível para iPhone na App Store.</p>
          </div>
        </div>
        <div className="lp-heroi-foto">
          <img src={fotoHeroi} alt="Eletricista sorrindo de braços cruzados ao lado de uma mulher usando o celular"
               width={1536} height={1024} fetchPriority="high" />
          <svg className="lp-curva" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
            <path d="M14 100 C 2 70, 6 30, 20 14 C 28 6, 34 6, 70 6" />
          </svg>
          <ul className="lp-flutua">
            <li><span className="lima"><Icone nome="pino" tamanho={18} /></span>Serviços perto de você</li>
            <li><span className="azul"><Icone nome="celular" tamanho={18} /></span>Cadastro rápido pelo celular</li>
          </ul>
        </div>
      </section>

      <ul className="lp-faixa-confianca" aria-label="Por que usar o Bikinho">
        <li><Icone nome="pino" tamanho={24} /> Pessoas da sua região</li>
        <li><Icone nome="celular" tamanho={24} /> Cadastro sem senha</li>
        <li><Icone nome="escudo" tamanho={24} /> Pagamento após confirmação</li>
      </ul>

      <section id="servicos" className="lp-secao creme">
        <div className="lp-faixa">
          <h2 className="lp-h2">O que você precisa <span className="sublinhado">hoje?</span></h2>
          <div className="lp-destaques">
            {DESTAQUES.map((d) => (
              <button type="button" key={d.titulo} className="lp-destaque" onClick={ir("FORNECEDOR")} aria-label={`${d.titulo}: contratar`}>
                <img src={d.foto} alt={d.alt} width={960} height={720} loading="lazy" />
                <span className="lp-destaque-nome">{d.titulo}</span>
                <span className="lp-seta"><Icone nome="seta" tamanho={18} /></span>
              </button>
            ))}
          </div>
          <button type="button" className="lp-btn azul pequeno" aria-expanded={catalogo} aria-controls="catalogo"
            onClick={() => setCatalogo((v) => !v)}>
            {catalogo ? "Esconder as profissões" : "Ver todas as profissões"}
          </button>
          {catalogo && <Catalogo aoEscolher={ir("FORNECEDOR")} />}
        </div>
      </section>

      <section className="lp-secao branca">
        <div className="lp-faixa">
          <h2 className="lp-h2">Comece seu cadastro</h2>
          <div className="lp-cadastros">
            <article>
              <span className="lp-letra">C</span>
              <h3>Contratante</h3>
              <p>Encontre alguém de confiança para resolver seu serviço.</p>
              <button type="button" className="lp-btn azul pequeno" onClick={ir("FORNECEDOR")}>Abrir cadastro</button>
            </article>
            <article>
              <span className="lp-letra">P</span>
              <h3>Prestador</h3>
              <p>Encontre bicos perto de você, mostre seu trabalho e receba pelos serviços.</p>
              <button type="button" className="lp-btn azul pequeno" onClick={ir("PRESTADOR")}>Abrir cadastro</button>
            </article>
          </div>
          <div id="como-funciona" className="lp-como">
            <h3>Como funciona</h3>
            <ol>
              {COMO_FUNCIONA.map((p) => (
                <li key={p.titulo}><Icone nome={p.icone} tamanho={20} /><div><b>{p.titulo}</b><p>{p.texto}</p></div></li>
              ))}
            </ol>
          </div>
        </div>
      </section>

      <section id="seguranca" className="lp-secao creme">
        <div className="lp-faixa">
          <h2 className="lp-h2">Segurança</h2>
          <div className="lp-confianca">
            {CONFIANCA.map((c) => (
              <article key={c.titulo}>
                <span className="lp-letra"><Icone nome={c.icone} tamanho={20} /></span>
                <h3>{c.titulo}</h3>
                <p>{c.texto}</p>
              </article>
            ))}
          </div>
        </div>
      </section>
    </Casca>
  );
}

/** Todas as profissões do catálogo, com busca. Escolher uma leva a contratar. */
function Catalogo({ aoEscolher }: { aoEscolher: () => void }) {
  const grupos = useProfissoes();
  const [busca, setBusca] = useState("");
  const termo = normalizar(busca.trim());
  const visiveis = (grupos.data ?? [])
    .map((g) => ({ nome: g.nome ?? "", profissoes: (g.profissoes ?? []).filter((p) => !termo || normalizar(`${p.nome} ${g.nome}`).includes(termo)) }))
    .filter((g) => g.profissoes.length > 0);
  return (
    <div id="catalogo" className="lp-catalogo">
      <input type="search" placeholder="Buscar profissão (ex.: eletricista, babá, DJ)" aria-label="Buscar profissão"
        value={busca} onChange={(e) => setBusca(e.target.value)} />
      <AvisoErro erro={grupos.error} />
      {grupos.isSuccess && visiveis.length === 0 && <p className="sub">Nenhuma profissão encontrada.</p>}
      {visiveis.map((g) => (
        <div key={g.nome}>
          <h3>{g.nome}</h3>
          <ul>
            {g.profissoes.map((p) => <li key={p.id}><button type="button" onClick={aoEscolher}>{p.nome}</button></li>)}
          </ul>
        </div>
      ))}
    </div>
  );
}

/** Entrar no Bikinho: uma página só, como no Lovable. O papel escolhido já vem marcado no cadastro. */
export function PaginaEntrar() {
  const [papel, setPapel] = useState<Papel | null>(papelEscolhido());
  function escolher(p: Papel) { lembrarPapel(p); setPapel(p); }
  return (
    <Casca>
      <div className="lp-entrar">
        <h1 className="lp-h2">Entrar no Bikinho</h1>
        <p className="lp-entrar-sub">Pelo celular, com um código. Sem senha. Serve para entrar e para criar sua conta.</p>
        <fieldset className="lp-papel">
          <legend>Primeira vez? Como você quer usar o Bikinho?</legend>
          <div>
            {([["FORNECEDOR", "Quero contratar"], ["PRESTADOR", "Quero oferecer serviços"]] as const).map(([valor, rotulo]) => (
              <button key={valor} type="button" aria-pressed={papel === valor} onClick={() => escolher(valor)}>{rotulo}</button>
            ))}
          </div>
        </fieldset>
        <div className="lp-entrar-cartao"><CartaoEntrar destino="/" semCabecalho /></div>
        <p className="lp-entrar-ajuda">Problema para entrar? <LinkSuporte assunto="Não consigo entrar" /></p>
      </div>
    </Casca>
  );
}

/** Login sem senha: celular → código de 6 números. */
export function CartaoEntrar({ telefoneRef, destino, aviso, semCabecalho }: {
  telefoneRef?: RefObject<HTMLInputElement | null>;
  /** Na página "Entrar no Bikinho" o título já está em cima. */
  semCabecalho?: boolean;
  /** Para onde ir depois de entrar; em URL privada, a própria URL. */
  destino: string;
  aviso?: string;
}) {
  const { entrar } = useSessao();
  const navegar = useNavigate();
  const [etapa, setEtapa] = useState<"telefone" | "codigo">("telefone");
  const [telefone, setTelefone] = useState("");
  const [codigo, setCodigo] = useState("");
  const [erro, setErro] = useState<unknown>(null);
  const [enviando, setEnviando] = useState(false);
  const [codigoDev, setCodigoDev] = useState<string | null>(null);

  async function pedirCodigo(e?: FormEvent) {
    e?.preventDefault();
    setErro(null);
    setEnviando(true);
    try {
      const r = await dados(api.POST("/api/v1/auth/otp", { body: { telefone } }));
      // só vem quando a API roda em modo de desenvolvimento (BIKINHO_OTP_MOSTRAR_CODIGO)
      setCodigoDev(r?.codigoDev ?? null);
      setCodigo(r?.codigoDev ?? "");
      setEtapa("codigo");
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  async function confirmar(e: FormEvent) {
    e.preventDefault();
    setErro(null);
    setEnviando(true);
    try {
      const me = await entrar(telefone, codigo);
      navegar(me.cadastroCompleto ? destino : "/cadastro", { replace: true });
    } catch (x) {
      setErro(x);
    } finally {
      setEnviando(false);
    }
  }

  if (etapa === "codigo") {
    return (
      <form onSubmit={confirmar}>
        <div className="cartao-cab">
          <p className="sobretitulo">Quase lá</p>
          <h2>Digite o código</h2>
          <p className="sub">Enviamos 6 números para {telefone}. Vale por 5 minutos.</p>
        </div>
        {codigoDev && (
          <div className="aviso info">Modo de desenvolvimento: o código é <b>{codigoDev}</b> e já está preenchido.</div>
        )}
        <AvisoErro erro={erro} />
        <label className="campo">
          Código
          <input className="codigo-input" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required
            value={codigo} onChange={(e) => setCodigo(e.target.value.replace(/\D/g, ""))} autoFocus />
        </label>
        <button className="btn primario grande largo" disabled={enviando || codigo.length !== 6}>
          {enviando ? "Entrando…" : <>Entrar <Icone nome="seta" tamanho={18} /></>}
        </button>
        <div className="cartao-links">
          <button type="button" className="link-btn" onClick={() => { setEtapa("telefone"); setCodigo(""); }}>Trocar número</button>
          <button type="button" className="link-btn" onClick={() => pedirCodigo()} disabled={enviando}>Reenviar código</button>
        </div>
      </form>
    );
  }

  return (
    <form onSubmit={pedirCodigo}>
      {!semCabecalho && (
        <div className="cartao-cab">
          <h2>Entre para continuar</h2>
        </div>
      )}
      {aviso && <div className="aviso info">{aviso}</div>}
      <AvisoErro erro={erro} />
      <label className="campo" htmlFor="telefone">Celular com DDD</label>
      <input id="telefone" ref={telefoneRef} className="entrada-telefone" type="tel" inputMode="tel" autoComplete="tel-national" required
        placeholder="(11) 98888-1020" aria-describedby="telefone-ajuda" value={telefone} onChange={(e) => setTelefone(e.target.value)} />
      <p id="telefone-ajuda" className="ajuda">Mandamos um código para confirmar seu número.</p>
      <button className="btn primario grande largo" disabled={enviando}>
        {enviando ? "Enviando…" : <>Receber código <Icone nome="seta" tamanho={18} /></>}
      </button>
      <p className="protegido"><Icone nome="cadeado" tamanho={14} /> Seus dados ficam protegidos.</p>
    </form>
  );
}

/** URL privada sem sessão (link salvo, sessão vencida): só a entrada, e depois volta para a mesma URL. */
export function EntrarParaContinuar({ expirou }: { expirou: boolean }) {
  const destino = window.location.pathname + window.location.search;
  return (
    <Casca>
      <div className="lp-entrar">
        <h1 className="lp-h2">Entrar no Bikinho</h1>
        <div className="lp-entrar-cartao">
          <CartaoEntrar destino={destino} semCabecalho
            aviso={expirou ? "Sua sessão expirou. Entre de novo para continuar de onde parou." : "Entre para continuar."} />
        </div>
        <p className="lp-entrar-ajuda">Problema para entrar? <LinkSuporte assunto="Não consigo entrar" /></p>
      </div>
    </Casca>
  );
}
