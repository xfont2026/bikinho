import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useRef, useState, type FormEvent } from "react";
import { Link } from "react-router";
import type { ArquivoInfo, PerfilProfissional } from "@bikinho/api-client";
import { api, dados, urlArquivo } from "../api";
import { data } from "../formato";
import { AvisoErro, mensagemDeErro } from "./Erro";
import { useToast } from "./Toast";

const MAX_APRESENTACAO = 600;
const MAX_PORTFOLIO = 12;
const MAX_CERTIFICADOS = 10;

/**
 * Reduz a foto no navegador antes de enviar (celular tira foto de 4–12 MB) e já deixa em pé: o navegador aplica a
 * orientação do EXIF ao desenhar. A API regrava de novo e tira qualquer metadado que sobrar.
 */
async function reduzir(arquivo: File, maxLado: number): Promise<Blob> {
  const bmp = await createImageBitmap(arquivo, { imageOrientation: "from-image" }).catch(() => null);
  if (!bmp) throw new Error("Não deu para abrir essa imagem. Use uma foto em JPG ou PNG.");
  const escala = Math.min(1, maxLado / Math.max(bmp.width, bmp.height));
  const c = document.createElement("canvas");
  c.width = Math.max(1, Math.round(bmp.width * escala));
  c.height = Math.max(1, Math.round(bmp.height * escala));
  const ctx = c.getContext("2d")!;
  ctx.fillStyle = "#fff";
  ctx.fillRect(0, 0, c.width, c.height);
  ctx.drawImage(bmp, 0, 0, c.width, c.height);
  bmp.close();
  return new Promise((ok, erro) => c.toBlob((b) => (b ? ok(b) : erro(new Error("Não deu para preparar a foto."))), "image/jpeg", 0.88));
}

function formulario(arquivo: Blob, nome = "foto.jpg") {
  const f = new FormData();
  f.append("arquivo", arquivo, nome);
  return f;
}

function useAtualizarPerfil() {
  const qc = useQueryClient();
  return () => qc.invalidateQueries({ queryKey: ["prestador"] });
}

/** Foto, apresentação, disponibilidade, portfólio e certificados: o que o contratante vê antes de pagar. */
export function Vitrine({ perfil, meuId }: { perfil?: PerfilProfissional; meuId?: string }) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  const disponivel = perfil?.disponivel ?? true;

  const disponibilidade = useMutation({
    mutationFn: (d: boolean) => dados(api.PUT("/api/v1/prestadores/me/disponibilidade", { body: { disponivel: d } })),
    onSuccess: (p) => { atualizar(); toast(p.disponivel ? "Você voltou a receber avisos de bico novo." : "Pronto: sem avisos de bico novo até você voltar."); },
  });

  const preenchidos = [!!perfil?.foto, !!perfil?.apresentacao, (perfil?.portfolio?.length ?? 0) > 0].filter(Boolean).length;

  return (
    <section className="painel vitrine" aria-labelledby="titulo-vitrine">
      <div className="vitrine-cab">
        <div>
          <h2 id="titulo-vitrine">Sua vitrine</h2>
          <p className="sub">O contratante vê isto antes de pagar. Perfil com foto e trabalhos anteriores passa mais confiança.</p>
        </div>
        {meuId && <Link className="btn contorno sm" to={`/prestadores/${meuId}`}>Ver como o contratante vê</Link>}
      </div>
      {preenchidos < 3 && (
        <p className="vitrine-falta">
          {preenchidos} de 3 feitos: {[!perfil?.foto && "foto", !perfil?.apresentacao && "apresentação", !(perfil?.portfolio?.length) && "fotos de trabalhos"].filter(Boolean).join(", ")}.
        </p>
      )}

      <div className="vitrine-topo">
        <FotoPerfil foto={perfil?.foto} />
        <div className={`disponivel-caixa${disponivel ? " ligado" : ""}`}>
          <label className="interruptor">
            <input type="checkbox" role="switch" checked={disponivel} disabled={disponibilidade.isPending}
                   onChange={(e) => disponibilidade.mutate(e.target.checked)} />
            <span aria-hidden="true" />
            <b>{disponivel ? "Aceitando bicos" : "Sem agenda no momento"}</b>
          </label>
          <small>{disponivel
            ? "Você recebe aviso de bico novo no seu raio."
            : "Sem avisos de bico novo, e seu perfil mostra que você está sem agenda. Os trabalhos já combinados continuam."}</small>
          <AvisoErro erro={disponibilidade.error} />
        </div>
      </div>

      <Apresentacao perfil={perfil} />
      <Portfolio fotos={perfil?.portfolio ?? []} />
      <Certificados lista={perfil?.certificados ?? []} />
    </section>
  );
}

function FotoPerfil({ foto }: { foto?: ArquivoInfo }) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  const entrada = useRef<HTMLInputElement>(null);
  const enviar = useMutation({
    mutationFn: async (f: File) => dados(api.PUT("/api/v1/prestadores/me/foto", { body: formulario(await reduzir(f, 800)) as never })),
    onSuccess: () => { atualizar(); toast("Foto salva."); },
  });
  const remover = useMutation({
    mutationFn: () => dados(api.DELETE("/api/v1/prestadores/me/foto")),
    onSuccess: () => { atualizar(); toast("Foto removida."); },
  });
  return (
    <div className="foto-perfil">
      <div className="avatar grande">
        {foto ? <img src={urlArquivo(foto.id)} alt="Sua foto de perfil" /> : <span aria-hidden="true">📷</span>}
      </div>
      <div>
        <b>Foto de perfil</b>
        <small>Rosto bem visível, de frente. Sem óculos escuros.</small>
        <div className="acoes-linha">
          <button type="button" className="btn bico sm" disabled={enviar.isPending} onClick={() => entrada.current?.click()}>
            {enviar.isPending ? "Enviando…" : foto ? "Trocar foto" : "Enviar foto"}
          </button>
          {foto && <button type="button" className="btn perigo sm" disabled={remover.isPending} onClick={() => remover.mutate()}>Remover</button>}
        </div>
        <input ref={entrada} type="file" accept="image/jpeg,image/png" hidden
               onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ""; if (f) enviar.mutate(f); }} />
        <AvisoErro erro={enviar.error ?? remover.error} />
      </div>
    </div>
  );
}

function Apresentacao({ perfil }: { perfil?: PerfilProfissional }) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  const [texto, setTexto] = useState<string | null>(null);
  const [anos, setAnos] = useState<string | null>(null);
  const valorTexto = texto ?? perfil?.apresentacao ?? "";
  const valorAnos = anos ?? (perfil?.anosExperiencia != null ? String(perfil.anosExperiencia) : "");
  const salvar = useMutation({
    mutationFn: () => dados(api.PUT("/api/v1/prestadores/me/apresentacao", {
      body: { apresentacao: valorTexto.trim() || undefined, anosExperiencia: valorAnos === "" ? undefined : Number(valorAnos) },
    })),
    onSuccess: () => { setTexto(null); setAnos(null); atualizar(); toast("Apresentação salva."); },
  });
  const mudou = texto !== null || anos !== null;
  function enviar(e: FormEvent) {
    e.preventDefault();
    salvar.mutate();
  }
  return (
    <form className="vitrine-bloco" onSubmit={enviar}>
      <h3>Apresentação</h3>
      <label className="campo">
        <span className="rotulo">Conte o que você faz bem <small>{valorTexto.length}/{MAX_APRESENTACAO}</small></span>
        <textarea maxLength={MAX_APRESENTACAO} value={valorTexto} onChange={(e) => setTexto(e.target.value)}
                  placeholder="Ex.: Eletricista há 10 anos, com curso NR-10. Faço instalação de chuveiro, troca de disjuntor e quadro de luz. Levo minhas ferramentas." />
        <span className="dica">Não coloque telefone nem endereço: o contato aparece para o contratante depois do pagamento.</span>
      </label>
      <label className="campo anos">
        Anos de experiência
        <input type="number" inputMode="numeric" min={0} max={60} value={valorAnos} onChange={(e) => setAnos(e.target.value)} />
      </label>
      <AvisoErro erro={salvar.error} />
      <button className="btn bico" disabled={!mudou || salvar.isPending}>{salvar.isPending ? "Salvando…" : "Salvar apresentação"}</button>
    </form>
  );
}

function Portfolio({ fotos }: { fotos: ArquivoInfo[] }) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  const entrada = useRef<HTMLInputElement>(null);
  const [legenda, setLegenda] = useState("");
  const enviar = useMutation({
    mutationFn: async (f: File) => dados(api.POST("/api/v1/prestadores/me/portfolio", {
      params: { query: { titulo: legenda.trim() || undefined } },
      body: formulario(await reduzir(f, 1600)) as never,
    })),
    onSuccess: () => { setLegenda(""); atualizar(); toast("Foto adicionada ao portfólio."); },
  });
  const apagar = useApagarArquivo("Foto apagada.");
  const cheio = fotos.length >= MAX_PORTFOLIO;
  return (
    <div className="vitrine-bloco">
      <h3>Fotos de trabalhos <small>{fotos.length}/{MAX_PORTFOLIO}</small></h3>
      <p className="sub">Antes e depois, serviço pronto. Só fotos suas, sem rosto de cliente, placa de carro ou número de casa.</p>
      {fotos.length > 0 && (
        <ul className="galeria">
          {fotos.map((f) => (
            <li key={f.id}>
              <img src={urlArquivo(f.id)} alt={f.titulo ?? "Foto de trabalho"} loading="lazy" />
              {f.titulo && <span>{f.titulo}</span>}
              <button type="button" className="apagar" aria-label={`Apagar ${f.titulo ?? "foto"}`} disabled={apagar.isPending}
                      onClick={() => confirm("Apagar esta foto do portfólio?") && apagar.mutate(f.id!)}>×</button>
            </li>
          ))}
        </ul>
      )}
      {!cheio && (
        <div className="enviar-linha">
          <label className="campo">
            Legenda (opcional)
            <input value={legenda} maxLength={80} onChange={(e) => setLegenda(e.target.value)} placeholder="Ex.: Quadro de luz novo" />
          </label>
          <button type="button" className="btn contorno" disabled={enviar.isPending} onClick={() => entrada.current?.click()}>
            {enviar.isPending ? "Enviando…" : "+ Adicionar foto"}
          </button>
          <input ref={entrada} type="file" accept="image/jpeg,image/png" hidden
                 onChange={(e) => { const f = e.target.files?.[0]; e.target.value = ""; if (f) enviar.mutate(f); }} />
        </div>
      )}
      <AvisoErro erro={enviar.error ?? apagar.error} />
    </div>
  );
}

function Certificados({ lista }: { lista: ArquivoInfo[] }) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  const entrada = useRef<HTMLInputElement>(null);
  const [titulo, setTitulo] = useState("");
  const [arquivo, setArquivo] = useState<File | null>(null);
  const enviar = useMutation({
    mutationFn: async () => {
      if (!arquivo) throw new Error("Escolha o arquivo do certificado.");
      const pdf = arquivo.type === "application/pdf";
      if (pdf && arquivo.size > 5 * 1024 * 1024) throw new Error("O PDF pode ter até 5 MB.");
      const corpo = pdf ? formulario(arquivo, "certificado.pdf") : formulario(await reduzir(arquivo, 2000));
      return dados(api.POST("/api/v1/prestadores/me/certificados", { params: { query: { titulo: titulo.trim() } }, body: corpo as never }));
    },
    onSuccess: () => { setTitulo(""); setArquivo(null); atualizar(); toast("Certificado enviado."); },
  });
  const apagar = useApagarArquivo("Certificado apagado.");

  async function abrir(id: string) {
    try {
      const { data: blob, error } = await api.GET("/api/v1/arquivos/{id}", { params: { path: { id } }, parseAs: "blob" });
      if (error || !blob) throw new Error("Não deu para abrir o certificado.");
      const url = URL.createObjectURL(blob as Blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = (blob as Blob).type === "application/pdf" ? "certificado.pdf" : "certificado.jpg";
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 10_000);
    } catch (e) {
      toast(mensagemDeErro(e));
    }
  }

  function enviarForm(e: FormEvent) {
    e.preventDefault();
    enviar.mutate();
  }

  return (
    <div className="vitrine-bloco">
      <h3>Cursos e certificados <small>{lista.length}/{MAX_CERTIFICADOS}</small></h3>
      <p className="sub">
        O arquivo fica só com você e o suporte do Bikinho. Quem contrata vê só o nome do curso, marcado como
        "enviado pelo prestador": o Bikinho ainda não confere certificados.
      </p>
      {lista.length > 0 && (
        <ul className="certificados">
          {lista.map((c) => (
            <li key={c.id}>
              <span aria-hidden="true">🎓</span>
              <div><b>{c.titulo}</b><small>Enviado em {data(c.criadoEm?.slice(0, 10))}</small></div>
              <button type="button" className="btn contorno sm" onClick={() => abrir(c.id!)}>Baixar</button>
              <button type="button" className="btn perigo sm" disabled={apagar.isPending} onClick={() => confirm(`Apagar o certificado "${c.titulo}"?`) && apagar.mutate(c.id!)}>Apagar</button>
            </li>
          ))}
        </ul>
      )}
      {lista.length < MAX_CERTIFICADOS && (
        <form className="enviar-linha" onSubmit={enviarForm}>
          <label className="campo">
            Nome do curso
            <input value={titulo} maxLength={80} required onChange={(e) => setTitulo(e.target.value)} placeholder="Ex.: NR-10 — Senai" />
          </label>
          <button type="button" className="btn contorno" onClick={() => entrada.current?.click()}>
            {arquivo ? arquivo.name.slice(0, 24) : "Escolher arquivo"}
          </button>
          <input ref={entrada} type="file" accept="application/pdf,image/jpeg,image/png" hidden
                 onChange={(e) => setArquivo(e.target.files?.[0] ?? null)} />
          <button className="btn bico" disabled={!arquivo || !titulo.trim() || enviar.isPending}>{enviar.isPending ? "Enviando…" : "Enviar"}</button>
        </form>
      )}
      <AvisoErro erro={enviar.error ?? apagar.error} />
    </div>
  );
}

function useApagarArquivo(ok: string) {
  const atualizar = useAtualizarPerfil();
  const toast = useToast();
  return useMutation({
    mutationFn: (id: string) => dados(api.DELETE("/api/v1/prestadores/me/arquivos/{arquivoId}", { params: { path: { arquivoId: id } } })),
    onSuccess: () => { atualizar(); toast(ok); },
  });
}
