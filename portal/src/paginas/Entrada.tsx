import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef, useState, type FormEvent, type RefObject } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Icone, type NomeIcone } from "../componentes/Icone";
import { Marca } from "../componentes/Marca";
import { LinkSuporte } from "../componentes/Suporte";
import { reais } from "../formato";
import { useSessao } from "../sessao";

const PASSOS: Array<[NomeIcone, string]> = [
  ["prancheta", "Publica"],
  ["pessoaOk", "Alguém perto aceita"],
  ["martelo", "Executa"],
  ["checkCirculo", "Você confirma"],
  ["carteira", "Pagamento liberado"],
];

const SERVICOS: Array<[NomeIcone, string, string, "mint" | "ceu" | "sol"]> = [
  ["brilho", "Limpeza", "Casa, apartamento ou escritório", "mint"],
  ["chave", "Reparos", "Pequenos consertos e instalações", "ceu"],
  ["caixa", "Entregas", "Retiradas e entregas na região", "sol"],
  ["livro", "Aulas", "Reforço, música e habilidades", "ceu"],
  ["pata", "Pets", "Passeio, banho e companhia", "sol"],
  ["folha", "Jardim", "Poda, plantio e manutenção", "mint"],
];

const SEGURANCA: Array<[NomeIcone, string, string]> = [
  ["carteira", "Pagamento com confirmação", "O dinheiro só é liberado depois que o serviço é confirmado."],
  ["celular", "Acesso sem senha", "Entre com seu celular e receba um código. Simples assim."],
  ["pino", "Conexões na região", "Aproxime quem precisa de quem sabe fazer no mesmo bairro."],
];

type Papel = "PRESTADOR" | "FORNECEDOR";
const CHAVE_PAPEL = "bikinho.papel";

function lembrarPapel(p: Papel) {
  try { sessionStorage.setItem(CHAVE_PAPEL, p); } catch { /* navegação privada: o cadastro pergunta de novo */ }
}

/** Papel escolhido na página inicial ("Quero fazer um bico" ou "Preciso de um bico"), para já vir marcado no cadastro. */
export function papelEscolhido(): Papel | null {
  try {
    const p = sessionStorage.getItem(CHAVE_PAPEL);
    return p === "PRESTADOR" || p === "FORNECEDOR" ? p : null;
  } catch { return null; }
}

/** Página inicial para quem não entrou: apresenta o Bikinho e faz o login por código no celular. */
export function Entrada() {
  const telefoneRef = useRef<HTMLInputElement>(null);

  /** Leva ao cartão de entrada e já deixa o cursor no campo do celular. O papel escolhido vem marcado no cadastro. */
  function irParaEntrar(papel?: Papel) {
    if (papel) lembrarPapel(papel);
    document.getElementById("entrar")?.scrollIntoView({ behavior: "smooth", block: "center" });
    telefoneRef.current?.focus({ preventScroll: true });
  }

  return (
    <div className="inicio">
      <header className="inicio-topo">
        <div className="faixa">
          <Marca href="#inicio" />
          <nav aria-label="Navegação principal">
            <a href="#como-funciona">Como funciona</a>
            <a href="#servicos">Serviços</a>
            <a href="#taxas">Taxas</a>
            <a href="#seguranca">Segurança</a>
          </nav>
          <a href="#entrar" className="btn primario" onClick={(e) => { e.preventDefault(); irParaEntrar(); }}>
            Entrar <Icone nome="seta" tamanho={16} />
          </a>
        </div>
      </header>

      <main id="inicio">
        <section className="heroi">
          <div className="faixa heroi-grade">
            <div className="heroi-texto aparece">
              <p className="selo"><Icone nome="pino" tamanho={16} /> O bairro se ajuda. O Bikinho conecta.</p>
              <h1>
                de bico em bico,
                <span>o bolso <em>enche.</em></span>
              </h1>
              <p className="texto">
                Pequenos serviços no seu bairro. Quem precisa publica, quem mora perto faz, e o dinheiro só sai depois que o serviço é confirmado.
              </p>
              <div className="heroi-acoes">
                <a href="#entrar" className="btn primario grande" onClick={(e) => { e.preventDefault(); irParaEntrar("PRESTADOR"); }}>
                  Quero fazer um bico <Icone nome="seta" tamanho={18} />
                </a>
                <a href="#entrar" className="btn contorno grande" onClick={(e) => { e.preventDefault(); irParaEntrar("FORNECEDOR"); }}>
                  Preciso de um bico
                </a>
              </div>
              <ul className="garantias">
                <li><Icone nome="check" tamanho={16} /> Gente da sua região</li>
                <li><Icone nome="check" tamanho={16} /> Sem senha</li>
                <li><Icone nome="check" tamanho={16} /> Pagamento confirmado</li>
              </ul>
            </div>

            <div className="heroi-cartao aparece depois">
              <div className="fundo-menta" aria-hidden="true" />
              <p className="etiqueta" aria-hidden="true"><span><Icone nome="aperto" tamanho={15} /></span> Feito entre vizinhos</p>
              <div id="entrar" className="cartao-entrar">
                <CartaoEntrar telefoneRef={telefoneRef} destino="/" />
              </div>
            </div>
          </div>

          <div id="como-funciona" className="faixa">
            <div className="passos">
              <div className="passos-cab">
                <div>
                  <p className="sobretitulo">Do começo ao fim</p>
                  <h2>Tudo combinado, tudo claro.</h2>
                </div>
                <p className="sub">Cinco passos. Nenhuma complicação.</p>
              </div>
              <ol>
                {PASSOS.map(([icone, nome], i) => (
                  <li key={nome}>
                    <div><span className="quadro"><Icone nome={icone} /></span><small>0{i + 1}</small></div>
                    <b>{nome}</b>
                  </li>
                ))}
              </ol>
            </div>
          </div>
        </section>

        <section id="servicos" className="servicos">
          <div className="faixa">
            <div className="titulo-centro">
              <p className="sobretitulo">Tem bico de todo tipo</p>
              <h2>Serviços que cabem na rotina.</h2>
              <p className="sub">Daquela ajuda em casa a uma habilidade especial: tem sempre alguém por perto que pode fazer.</p>
            </div>
            <div className="servicos-grade">
              {SERVICOS.map(([icone, nome, desc, cor]) => (
                <article key={nome}>
                  <span className={`quadro ${cor}`}><Icone nome={icone} tamanho={24} /></span>
                  <div><h3>{nome}</h3><p>{desc}</p></div>
                </article>
              ))}
            </div>
          </div>
        </section>

        <section className="publicos">
          <div className="faixa publicos-grade">
            <article className="publico escuro">
              <span className="quadro"><Icone nome="prancheta" tamanho={24} /></span>
              <p className="sobretitulo">Para quem precisa</p>
              <h2>Resolva o que precisa, bem perto de casa.</h2>
              <ul>
                <li><Icone nome="checkCirculo" /> Publique o serviço que você precisa.</li>
                <li><Icone nome="checkCirculo" /> Receba contato de quem está na região.</li>
                <li><Icone nome="checkCirculo" /> Confirme antes de liberar o pagamento.</li>
              </ul>
            </article>
            <article className="publico sol">
              <span className="quadro"><Icone nome="carteira" tamanho={24} /></span>
              <p className="sobretitulo">Para quem faz</p>
              <h2>Sua habilidade pode virar renda no bairro.</h2>
              <ul>
                <li><Icone nome="checkCirculo" /> Encontre pequenos serviços na sua região.</li>
                <li><Icone nome="checkCirculo" /> Escolha os bicos que combinam com você.</li>
                <li><Icone nome="checkCirculo" /> Receba após a confirmação do serviço.</li>
              </ul>
            </article>
          </div>
        </section>

        <QuantoCusta />

        <section id="seguranca" className="seguranca">
          <div className="faixa seguranca-grade">
            <div>
              <span className="quadro grande"><Icone nome="escudo" tamanho={26} /></span>
              <p className="sobretitulo">Confiança em cada etapa</p>
              <h2>Segurança para os dois lados.</h2>
              <p className="sub">Um jeito simples de combinar serviços, com clareza do começo ao pagamento.</p>
              <p className="ajuda-contato"><Icone nome="aperto" tamanho={16} /> Dúvida ou problema? Fale com a gente: <LinkSuporte /></p>
            </div>
            <div className="seguranca-cards">
              {SEGURANCA.map(([icone, titulo, texto]) => (
                <article key={titulo}>
                  <span className="quadro"><Icone nome={icone} /></span>
                  <h3>{titulo}</h3>
                  <p>{texto}</p>
                </article>
              ))}
            </div>
          </div>
        </section>

        <section className="chamada-final">
          <div className="faixa">
            <div className="chamada-caixa">
              <div className="quadriculado" aria-hidden="true" />
              <div className="chamada-conteudo">
                <Marca href="#inicio" />
                <h2>Seu próximo bico pode estar na próxima rua.</h2>
                <p>Entre com seu celular e descubra o que o seu bairro tem a oferecer.</p>
                <a href="#entrar" className="btn bico grande" onClick={(e) => { e.preventDefault(); irParaEntrar(); }}>
                  Começar agora <Icone nome="seta" tamanho={18} />
                </a>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="inicio-rodape">
        <div className="faixa">
          <Marca href="#inicio" />
          <p className="sub">Pequenos serviços. Grandes encontros no bairro.</p>
          <div>
            <nav aria-label="Documentos"><LinkSuporte>Suporte</LinkSuporte><a href="/termos">Termos de uso</a><a href="/privacidade">Privacidade</a></nav>
            <small>Suporte: <LinkSuporte /></small>
            <small>© {new Date().getFullYear()} Bikinho. Feito para aproximar.</small>
          </div>
        </div>
      </footer>
    </div>
  );
}

/** Login sem senha: celular → código de 6 números. */
export function CartaoEntrar({ telefoneRef, destino, aviso }: {
  telefoneRef?: RefObject<HTMLInputElement | null>;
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
        <button className="btn bico grande largo" disabled={enviando || codigo.length !== 6}>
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
      <div className="cartao-cab">
        <p className="sobretitulo">Vamos começar?</p>
        <h2>Entrar ou criar conta</h2>
        <p className="sub">Um código no seu celular e você já está dentro.</p>
      </div>
      {aviso && <div className="aviso info">{aviso}</div>}
      <div className="dica-menta">
        <span className="quadro branco"><Icone nome="celular" /></span>
        <div><b>Simples pelo celular</b><small>Sem senha para lembrar.</small></div>
      </div>
      <AvisoErro erro={erro} />
      <label className="campo" htmlFor="telefone">Celular com DDD</label>
      <input id="telefone" ref={telefoneRef} className="entrada-telefone" type="tel" inputMode="tel" autoComplete="tel-national" required
        placeholder="(11) 98888-1020" aria-describedby="telefone-ajuda" value={telefone} onChange={(e) => setTelefone(e.target.value)} />
      <p id="telefone-ajuda" className="ajuda">Mandamos um código para confirmar seu número.</p>
      <button className="btn bico grande largo" disabled={enviando}>
        {enviando ? "Enviando…" : <>Receber código <Icone nome="seta" tamanho={18} /></>}
      </button>
      <p className="protegido"><Icone nome="cadeado" tamanho={14} /> Seus dados ficam protegidos.</p>
    </form>
  );
}

/** Taxas abertas: percentuais vigentes e um simulador com a mesma conta que a API faz ao publicar. */
function QuantoCusta() {
  const categorias = useQuery({ queryKey: ["categorias"], queryFn: () => dados(api.GET("/api/v1/categorias")) });
  const [cat, setCat] = useState("");
  const [qtd, setQtd] = useState("1");
  const escolhida = categorias.data?.find((c) => c.id === cat) ?? categorias.data?.[0];
  useEffect(() => { if (!cat && categorias.data?.[0]?.id) setCat(categorias.data[0].id); }, [cat, categorias.data]);

  const quantidade = Number(qtd.replace(",", "."));
  const valida = Number.isFinite(quantidade) && quantidade > 0 && quantidade <= 1000;
  const est = useQuery({
    queryKey: ["estimativa-publica", escolhida?.id, quantidade],
    enabled: !!escolhida?.id && valida,
    queryFn: () => dados(api.POST("/api/v1/estimativas", { body: { categoriaId: escolhida!.id!, quantidade, ajustePct: 0 } })),
    placeholderData: (anterior) => anterior,
  });
  const e = est.data;
  const pct = (v?: number) => (v == null ? "…" : `${String(v).replace(".", ",")}%`);

  return (
    <section id="taxas" className="taxas">
      <div className="faixa taxas-grade">
        <div>
          <p className="sobretitulo">Sem letra miúda</p>
          <h2>Quanto custa, com todas as contas.</h2>
          <p className="sub">
            O preço de cada bico sai de uma tabela por categoria e quem publica pode ajustar em até 30%. Em cima do valor do bico,
            o contratante paga a taxa de serviço e o prestador paga a comissão. O dinheiro fica guardado e só é liberado ao prestador
            depois da confirmação.
          </p>
          <div className="taxas-pct">
            <div><b>{pct(e?.taxaContratantePct)}</b><span>taxa de serviço, paga por quem contrata</span></div>
            <div><b>{pct(e?.comissaoPrestadorPct)}</b><span>comissão, descontada de quem faz</span></div>
          </div>
        </div>

        <div className="simulador">
          <p className="sobretitulo">Simule</p>
          <div className="linha2">
            <label className="campo">
              Serviço
              <select value={escolhida?.id ?? ""} onChange={(ev) => setCat(ev.target.value)}>
                {categorias.data?.map((c) => <option key={c.id} value={c.id}>{c.nome}</option>)}
              </select>
            </label>
            <label className="campo">
              Quantidade{escolhida?.unidade ? ` (${/[aeiou]$/.test(escolhida.unidade) ? `${escolhida.unidade}s` : escolhida.unidade})` : ""}
              <input inputMode="decimal" value={qtd} onChange={(ev) => setQtd(ev.target.value)} />
            </label>
          </div>
          <dl className="conta">
            <div><dt>Valor do bico</dt><dd>{reais(e?.valorCentavos)}</dd></div>
            <div><dt>Taxa de serviço ({pct(e?.taxaContratantePct)})</dt><dd>+ {reais(e ? (e.split?.contratantePagaCentavos ?? 0) - (e.valorCentavos ?? 0) : undefined)}</dd></div>
            <div className="total"><dt>Contratante paga</dt><dd>{reais(e?.split?.contratantePagaCentavos)}</dd></div>
            <div><dt>Comissão ({pct(e?.comissaoPrestadorPct)})</dt><dd>− {reais(e ? (e.valorCentavos ?? 0) - (e.split?.prestadorRecebeCentavos ?? 0) : undefined)}</dd></div>
            <div className="total"><dt>Prestador recebe</dt><dd>{reais(e?.split?.prestadorRecebeCentavos)}</dd></div>
          </dl>
          {!valida && <p className="ajuda">Informe uma quantidade maior que zero.</p>}
          <p className="ajuda">Exemplo com o preço de tabela. O valor final aparece antes de publicar e antes de pagar.</p>
        </div>
      </div>
    </section>
  );
}

/** URL privada sem sessão (link salvo, sessão vencida): só o cartão de entrada, e depois volta para a mesma URL. */
export function EntrarParaContinuar({ expirou }: { expirou: boolean }) {
  const destino = window.location.pathname + window.location.search;
  return (
    <div className="inicio">
      <header className="inicio-topo"><div className="faixa"><Marca /><a href="/" className="link-btn">Conhecer o Bikinho</a></div></header>
      <main className="heroi continuar">
        <div className="faixa">
          <div className="cartao-entrar">
            <CartaoEntrar destino={destino}
              aviso={expirou ? "Sua sessão expirou. Entre de novo para continuar de onde parou." : "Entre para continuar."} />
          </div>
          <p className="ajuda-contato">Problema para entrar? <LinkSuporte assunto="Não consigo entrar" /></p>
        </div>
      </main>
    </div>
  );
}
