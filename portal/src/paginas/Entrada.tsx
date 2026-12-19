import { useQuery } from "@tanstack/react-query";
import { useState, type FormEvent, type ReactNode, type RefObject } from "react";
import { Link, useNavigate } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Icone, type NomeIcone } from "../componentes/Icone";
import { Marca } from "../componentes/Marca";
import { LinkSuporte } from "../componentes/Suporte";
import { useSessao } from "../sessao";
import fotoHeroi from "../imagens/bikinho-home-hero.jpg";
import fotoLimpeza from "../imagens/bikinho-home-limpeza.jpg";
import fotoEletrica from "../imagens/bikinho-home-eletrica.jpg";
import fotoMontagem from "../imagens/bikinho-home-montagem.jpg";
import fotoJardinagem from "../imagens/bikinho-home-jardinagem.jpg";

/** Fotos ilustrativas (geradas por IA no projeto do Lovable): o rodapé avisa. Trocar por fotos reais do piloto, com autorização. */
const DESTAQUES = [
  { titulo: "Limpeza", foto: fotoLimpeza, alt: "Profissional de limpeza passando pano em uma bancada de cozinha" },
  { titulo: "Elétrica", foto: fotoEletrica, alt: "Eletricista trabalhando em um quadro de energia residencial" },
  { titulo: "Montagem de móveis", foto: fotoMontagem, alt: "Montador fixando a lateral de um guarda-roupa com uma parafusadeira" },
  { titulo: "Jardinagem", foto: fotoJardinagem, alt: "Jardineiro podando um arbusto florido em um quintal" },
];

type Passo = { icone: NomeIcone; titulo: string; texto: string };

const PASSOS_CONTRATAR: Passo[] = [
  { icone: "prancheta", titulo: "Publique", texto: "Conte o que precisa, onde e quando. O preço aparece antes de publicar." },
  { icone: "pessoaOk", titulo: "Escolha", texto: "Quem sabe fazer, perto de você, aceita. Veja o perfil, as fotos de trabalhos e as avaliações antes de pagar." },
  { icone: "escudo", titulo: "Pague com segurança", texto: "O Pix fica guardado e só é liberado ao profissional depois que você confirma o serviço." },
];

const PASSOS_OFERECER: Passo[] = [
  { icone: "celular", titulo: "Crie sua conta", texto: "Leva poucos minutos e é pelo celular, sem senha." },
  { icone: "prancheta", titulo: "Monte seu perfil", texto: "Marque todas as profissões que você faz, sua região, foto e fotos de trabalhos." },
  { icone: "carteira", titulo: "Aceite bicos", texto: "Receba aviso de bico perto de você e receba depois que o serviço é confirmado." },
];

const CONFIANCA: Passo[] = [
  { icone: "pessoaOk", titulo: "Perfis completos", texto: "Experiência, fotos de trabalhos e avaliações visíveis antes de pagar." },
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

/** Cabeçalho e rodapé das páginas públicas, como no projeto do Lovable. */
function Casca({ children }: { children: ReactNode }) {
  return (
    <div className="lp">
      <header className="lp-topo">
        <div className="lp-faixa lp-topo-linha">
          <Marca href="/" escura />
          <nav aria-label="Navegação principal">
            <a href="/#servicos">Serviços</a>
            <a href="/#como-funciona" className="so-largo">Como funciona</a>
          </nav>
          <Link to="/entrar" className="lp-btn-entrar">Entrar</Link>
        </div>
      </header>
      <main>{children}</main>
      <footer className="lp-rodape">
        <div className="lp-faixa lp-rodape-linha">
          <div>
            <Marca href="/" escura />
            <p className="lp-rodape-lema">Faz um Bikinho.</p>
          </div>
          <nav aria-label="Rodapé">
            <Link to="/entrar" onClick={() => lembrarPapel("PRESTADOR")}>Oferecer serviços</Link>
            <Link to="/entrar">Entrar</Link>
            <LinkSuporte>Suporte</LinkSuporte>
            <a href="/termos">Termos de uso</a>
            <a href="/privacidade">Privacidade</a>
          </nav>
          <p className="lp-rodape-nota">Fotos da página inicial são ilustrativas.</p>
        </div>
      </footer>
    </div>
  );
}

/** Página inicial para quem não entrou. */
export function Entrada() {
  const navegar = useNavigate();
  const categorias = useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")) });
  const ir = (papel?: Papel) => () => { if (papel) lembrarPapel(papel); navegar("/entrar"); };

  return (
    <Casca>
      <section className="lp-heroi">
        <div className="lp-faixa lp-heroi-grade">
          <div className="lp-entra">
            <p className="lp-selo"><Icone nome="pino" tamanho={16} /> Serviços do seu bairro</p>
            <h1 className="lp-titulo">
              Precisou?
              <span>Faz um Bikinho<i>.</i></span>
            </h1>
            <p className="lp-texto">Conectamos quem precisa de uma mão a quem sabe fazer no bairro.</p>
            <div className="lp-acoes">
              <button type="button" className="lp-btn lima" onClick={ir("PRESTADOR")}>
                Quero oferecer serviços <Icone nome="seta" tamanho={16} />
              </button>
              <button type="button" className="lp-btn azul" onClick={ir("FORNECEDOR")}>
                Quero contratar <Icone nome="seta" tamanho={16} />
              </button>
            </div>
          </div>
          <div className="lp-heroi-foto lp-entra depois">
            <div className="lp-moldura" aria-hidden="true" />
            <img src={fotoHeroi} alt="Eletricista sorrindo de braços cruzados ao lado de uma mulher usando o celular"
                 width={1536} height={1024} fetchPriority="high" />
            <p className="lp-etiqueta">Gente que sabe fazer</p>
          </div>
        </div>
      </section>

      <section id="servicos" className="lp-secao">
        <div className="lp-faixa">
          <div className="lp-secao-cab">
            <h2 className="lp-h2">O que você precisa hoje?</h2>
            <button type="button" className="lp-link" onClick={ir("FORNECEDOR")}>
              Publicar um bico <Icone nome="diagonal" tamanho={16} />
            </button>
          </div>
          <div className="lp-destaques">
            {DESTAQUES.map((d) => (
              <button type="button" key={d.titulo} className="lp-destaque" onClick={ir("FORNECEDOR")}>
                <img src={d.foto} alt={d.alt} width={960} height={720} loading="lazy" />
                <span className="lp-destaque-pe">
                  <span>{d.titulo}</span>
                  <span className="lp-bola"><Icone nome="diagonal" tamanho={16} /></span>
                </span>
              </button>
            ))}
          </div>
          {(categorias.data?.length ?? 0) > 0 && (
            <ul className="lp-categorias" aria-label="Categorias de serviço">
              {categorias.data!.map((c) => (
                <li key={c.id}><button type="button" onClick={ir("FORNECEDOR")}>{c.nome}</button></li>
              ))}
            </ul>
          )}
        </div>
      </section>

      <section id="como-funciona" className="lp-secao lp-cartao-fundo">
        <div className="lp-faixa">
          <h2 className="lp-h2">Como funciona</h2>
          <div className="lp-duas">
            <ListaPassos rotulo="Para quem quer contratar" passos={PASSOS_CONTRATAR} />
            <ListaPassos rotulo="Para quem quer oferecer serviços" passos={PASSOS_OFERECER} />
          </div>
        </div>
      </section>

      <section className="lp-secao">
        <div className="lp-faixa">
          <div className="lp-faixa-azul">
            <p className="lp-sobre">Para quem sabe fazer</p>
            <h2 className="lp-h2">Seu talento pode ajudar alguém por perto.</h2>
            <p>Cadastre todas as profissões que você faz em um único perfil e mostre seu trabalho.</p>
            <button type="button" className="lp-btn lima" onClick={ir("PRESTADOR")}>
              Criar meu perfil profissional <Icone nome="seta" tamanho={16} />
            </button>
          </div>
          <div className="lp-confianca">
            {CONFIANCA.map((c) => (
              <article key={c.titulo}>
                <Icone nome={c.icone} tamanho={24} />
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

function ListaPassos({ rotulo, passos }: { rotulo: string; passos: Passo[] }) {
  return (
    <article className="lp-passos">
      <p className="lp-sobre lima">{rotulo}</p>
      <ol>
        {passos.map((p, i) => (
          <li key={p.titulo}>
            <span className="lp-quadro"><Icone nome={p.icone} tamanho={20} /></span>
            <div>
              <h3>{i + 1}. {p.titulo}</h3>
              <p>{p.texto}</p>
            </div>
          </li>
        ))}
      </ol>
    </article>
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
