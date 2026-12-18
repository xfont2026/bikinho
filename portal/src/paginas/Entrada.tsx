import { useQuery } from "@tanstack/react-query";
import { Fragment, useEffect, useRef, useState, type FormEvent, type MouseEvent, type ReactNode, type RefObject } from "react";
import { useNavigate } from "react-router";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Icone, type NomeIcone } from "../componentes/Icone";
import { Marca } from "../componentes/Marca";
import { LinkSuporte } from "../componentes/Suporte";
import { reais } from "../formato";
import { useSessao } from "../sessao";

const PASSOS: Array<[NomeIcone, string, string]> = [
  ["prancheta", "Publica", "Conte o que precisa ou encontre um bico na sua região."],
  ["pessoaOk", "Conecta", "Quem está por perto e sabe fazer aceita o serviço."],
  ["martelo", "Faz", "O serviço acontece como combinado entre as partes."],
  ["checkCirculo", "Confirma", "Você confirma que tudo foi feito antes do pagamento."],
  ["carteira", "Recebe", "Com a confirmação, o pagamento é liberado."],
];

const FAIXA = ["Publicou", "Conectou", "Fez", "Confirmou", "Recebeu"];

const SERVICOS: Array<[NomeIcone, string, string, string]> = [
  ["brilho", "Limpeza", "Casa, apartamento ou escritório", "lima"],
  ["chave", "Reparos", "Pequenos consertos e instalações", "sec"],
  ["caixa", "Entregas", "Retiradas e entregas na região", "coral"],
  ["livro", "Aulas", "Reforço, música e habilidades", "ceu"],
  ["pata", "Pets", "Passeio, banho e companhia", "sol"],
  ["folha", "Jardim", "Poda, plantio e manutenção", "mint"],
];

const SEGURANCA: Array<[NomeIcone, string, string]> = [
  ["escudo", "Pagamento com confirmação", "O dinheiro só é liberado depois que o serviço é confirmado."],
  ["cadeado", "Acesso sem senha", "Entre com seu celular e receba um código. Simples assim."],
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

/** Cabeçalho escuro das páginas públicas. */
function Topo({ children }: { children?: ReactNode }) {
  return (
    <header className="inicio-topo">
      <div className="faixa"><Marca href="/" escura />{children}</div>
    </header>
  );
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
  const paraEntrar = (papel?: Papel) => (e: MouseEvent) => { e.preventDefault(); irParaEntrar(papel); };

  return (
    <div className="inicio">
      <a href="#entrar" className="aviso-topo" onClick={paraEntrar()}>
        <b>Faz um Bikinho</b><span className="ponto" aria-hidden="true" /><span>Pequenos serviços. Grandes possibilidades.</span>
        <Icone nome="seta" tamanho={14} />
      </a>
      <Topo>
        <nav aria-label="Navegação principal">
          <a href="#como-funciona">Como funciona</a>
          <a href="#servicos">Serviços</a>
          <a href="#taxas">Taxas</a>
          <a href="#seguranca">Segurança</a>
        </nav>
        <a href="#entrar" className="btn lima" onClick={paraEntrar()}>Entrar <Icone nome="diagonal" tamanho={16} /></a>
      </Topo>

      <main id="inicio">
        <section className="heroi">
          <div className="brilho-azul" aria-hidden="true" />
          <div className="faixa">
            <div className="heroi-grade">
              <div className="heroi-texto aparece">
                <p className="selo"><Icone nome="pino" tamanho={16} /> A plataforma de serviços do seu bairro</p>
                <h1>Faz um<span>Bikinho<i>.</i></span></h1>
                <p className="lema">De bico em bico, o bolso enche.</p>
                <p className="texto">O jeito simples de pedir ou fazer pequenos serviços perto de você. Quem precisa publica. Quem sabe fazer aceita.</p>
                <div className="heroi-acoes">
                  <a href="#entrar" className="btn lima grande" onClick={paraEntrar("PRESTADOR")}>
                    Quero fazer um bico <Icone nome="seta" tamanho={18} />
                  </a>
                  <a href="#entrar" className="btn vazado grande" onClick={paraEntrar("FORNECEDOR")}>Preciso de um bico</a>
                </div>
              </div>

              <div className="heroi-cartao aparece depois">
                <div className="moldura-lima" aria-hidden="true" />
                <p className="etiqueta" aria-hidden="true">Sem senha. Sem enrolação.</p>
                <div id="entrar" className="cartao-entrar">
                  <CartaoEntrar telefoneRef={telefoneRef} destino="/" />
                </div>
              </div>
            </div>
            <ul className="garantias">
              <li><Icone nome="pino" /> Gente da sua região</li>
              <li><Icone nome="celular" /> Acesso sem senha</li>
              <li><Icone nome="escudo" /> Pagamento após confirmação</li>
            </ul>
          </div>
        </section>

        <div className="faixa-passos" aria-hidden="true">
          {FAIXA.map((f, i) => (
            <Fragment key={f}>{i > 0 && <Icone nome="asterisco" tamanho={18} />}<b>{f}</b></Fragment>
          ))}
        </div>

        <section id="como-funciona" className="secao-clara">
          <div className="faixa">
            <div className="titulo-lado">
              <p className="sobretitulo">01 / Como funciona</p>
              <div>
                <h2>Do “preciso” ao “feito”. Sem complicar.</h2>
                <p className="sub">Uma jornada clara para quem pede e para quem faz, do primeiro contato à confirmação.</p>
              </div>
            </div>
            <ol className="passos">
              {PASSOS.map(([icone, nome, texto], i) => (
                <li key={nome}>
                  <div><span className="num">0{i + 1}</span><Icone nome={icone} /></div>
                  <h3>{nome}</h3>
                  <p>{texto}</p>
                </li>
              ))}
            </ol>
          </div>
        </section>

        <section id="servicos" className="servicos">
          <div className="faixa">
            <div className="titulo-linha">
              <div>
                <p className="sobretitulo">02 / Tem de tudo por perto</p>
                <h2>Qual é o seu Bikinho de hoje?</h2>
              </div>
              <p className="sub">Daquela ajuda em casa a uma habilidade especial: escolha uma categoria para começar.</p>
            </div>
            <div className="servicos-grade">
              {SERVICOS.map(([icone, nome, desc, cor], i) => (
                <a key={nome} href="#entrar" onClick={paraEntrar("FORNECEDOR")}>
                  <div className="servico-topo"><span className={`quadro ${cor}`}><Icone nome={icone} tamanho={22} /></span><small>0{i + 1}</small></div>
                  <h3>{nome}</h3>
                  <div className="servico-pe"><p>{desc}</p><Icone nome="diagonal" tamanho={16} /></div>
                </a>
              ))}
            </div>
          </div>
        </section>

        <section className="secao-clara publicos">
          <div className="faixa">
            <div className="rotulo-linha"><p className="sobretitulo">03 / Para todo mundo</p><span /></div>
            <div className="publicos-grade">
              <article className="publico azul">
                <div className="publico-topo"><span className="quadro"><Icone nome="prancheta" /></span><small>Para quem precisa</small></div>
                <h2>Peça. Combine. Resolva.</h2>
                <p>Encontre quem pode fazer o serviço que você precisa, bem perto de casa.</p>
                <a href="#entrar" onClick={paraEntrar("FORNECEDOR")}>Publicar um serviço <Icone nome="seta" tamanho={16} /></a>
              </article>
              <article className="publico lima">
                <div className="publico-topo"><span className="quadro"><Icone nome="carteira" /></span><small>Para quem faz</small></div>
                <h2>Sua habilidade vira renda.</h2>
                <p>Escolha os bicos que combinam com você e receba após a confirmação do serviço.</p>
                <a href="#entrar" onClick={paraEntrar("PRESTADOR")}>Encontrar um bico <Icone nome="seta" tamanho={16} /></a>
              </article>
            </div>
          </div>
        </section>

        <QuantoCusta />

        <section id="seguranca" className="seguranca">
          <div className="faixa seguranca-grade">
            <div>
              <p className="sobretitulo">05 / Confiança em cada etapa</p>
              <h2>Confiança não é detalhe. É o começo.</h2>
              <p className="sub">Clareza para combinar serviços, do primeiro contato ao pagamento.</p>
              <p className="ajuda-contato">Dúvida ou problema? Fale com a gente: <LinkSuporte /></p>
            </div>
            <div className="seguranca-itens">
              {SEGURANCA.map(([icone, titulo, texto]) => (
                <article key={titulo}>
                  <Icone nome={icone} tamanho={22} />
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
              <span className="asterisco-grande" aria-hidden="true"><Icone nome="asterisco" tamanho={150} /></span>
              <p className="hashtag">#FazUmBikinho</p>
              <h2>Seu bairro tem habilidade. Você tem o próximo passo.</h2>
              <div className="chamada-acoes">
                <a href="#entrar" className="btn tinta grande" onClick={paraEntrar()}>Faz um Bikinho <Icone nome="seta" tamanho={18} /></a>
                <p><Icone nome="check" tamanho={16} /> Comece pelo seu celular.</p>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="inicio-rodape">
        <div className="faixa">
          <div className="rodape-cima">
            <div>
              <Marca href="#inicio" />
              <p className="sub">Pequenos serviços. Grandes possibilidades.</p>
            </div>
            <nav aria-label="Rodapé">
              <a href="#como-funciona">Como funciona</a>
              <a href="#servicos">Serviços</a>
              <a href="#taxas">Taxas</a>
              <a href="#seguranca">Segurança</a>
              <LinkSuporte>Suporte</LinkSuporte>
              <a href="/termos">Termos de uso</a>
              <a href="/privacidade">Privacidade</a>
            </nav>
          </div>
          <div className="rodape-baixo">
            <p>© {new Date().getFullYear()} Bikinho. Suporte: <LinkSuporte /></p>
            <p>Feito para movimentar o bairro.</p>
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
      <div className="cartao-cab com-seta">
        <div>
          <p className="sobretitulo">Entre no movimento</p>
          <h2>Seu próximo bico começa aqui.</h2>
        </div>
        <span className="seta-lima" aria-hidden="true"><Icone nome="diagonal" tamanho={20} /></span>
      </div>
      {aviso && <div className="aviso info">{aviso}</div>}
      <div className="dica-sec">
        <span className="quadro branco"><Icone nome="celular" /></span>
        <div><b>Simples pelo celular</b><small>Sem senha para lembrar.</small></div>
      </div>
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
          <p className="sobretitulo">04 / Sem letra miúda</p>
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
      <Topo><a href="/" className="link-claro">Conhecer o Bikinho</a></Topo>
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
