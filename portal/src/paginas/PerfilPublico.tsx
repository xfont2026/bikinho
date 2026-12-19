import { useQuery } from "@tanstack/react-query";
import { useNavigate, useParams } from "react-router";
import { api, dados, urlArquivo } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Carregando } from "../componentes/Estado";
import { useSessao } from "../sessao";

function mesAno(iso?: string) {
  return iso ? new Date(iso).toLocaleDateString("pt-BR", { month: "long", year: "numeric" }) : "";
}

function iniciais(nome?: string) {
  return (nome ?? "?").split(/\s+/).map((p) => p[0]).slice(0, 2).join("").toUpperCase();
}

/** O prestador como o contratante vê: sem telefone, endereço ou documento. */
export function PerfilPublico() {
  const { id } = useParams();
  const { me } = useSessao();
  const navegar = useNavigate();
  const q = useQuery({
    queryKey: ["prestador-publico", id],
    queryFn: () => dados(api.GET("/api/v1/prestadores/{id}", { params: { path: { id: id! } } })),
    enabled: !!id,
  });
  if (q.isLoading) return <Carregando />;
  if (q.error || !q.data) return <><AvisoErro erro={q.error ?? new Error("Prestador não encontrado.")} /><button className="btn contorno" onClick={() => navegar(-1)}>Voltar</button></>;
  const p = q.data;
  const rep = p.reputacao;
  const meu = me?.id === p.id;

  return (
    <article className="perfil-publico">
      <button className="voltar" onClick={() => navegar(-1)}>← Voltar</button>
      {meu && <div className="aviso info">Assim o contratante vê o seu perfil. Para mudar, vá em Perfil e profissões.</div>}
      <header className="pp-topo">
        <div className="avatar enorme">
          {p.foto ? <img src={urlArquivo(p.foto)} alt={`Foto de ${p.nome}`} /> : <span>{iniciais(p.nome)}</span>}
        </div>
        <div className="pp-quem">
          <h1>{p.nome}</h1>
          <span className={`pp-agenda${p.disponivel ? " sim" : ""}`}>{p.disponivel ? "Aceitando bicos" : "Sem agenda no momento"}</span>
          {(p.profissoes?.length ?? 0) > 0 && (
            <ul className="pp-profissoes">{p.profissoes!.map((n) => <li key={n}>{n}</li>)}</ul>
          )}
        </div>
      </header>

      <dl className="pp-numeros">
        <div><dt>Avaliação</dt><dd>{rep?.avaliacoes ? <>{String(rep.media).replace(".", ",")} ★ <small>({rep.avaliacoes})</small></> : <small>Ainda sem avaliações</small>}</dd></div>
        <div><dt>Bicos concluídos</dt><dd>{p.bicosConcluidos ?? 0}</dd></div>
        {p.anosExperiencia != null && <div><dt>Experiência</dt><dd>{p.anosExperiencia} {p.anosExperiencia === 1 ? "ano" : "anos"}</dd></div>}
        <div><dt>No Bikinho desde</dt><dd>{mesAno(p.membroDesde)}</dd></div>
        {p.cidade && <div><dt>Atende em</dt><dd>{p.cidade}</dd></div>}
      </dl>

      {p.apresentacao && (
        <section className="painel">
          <h2>Sobre</h2>
          <p className="pp-texto">{p.apresentacao}</p>
        </section>
      )}

      {(p.portfolio?.length ?? 0) > 0 && (
        <section className="painel">
          <h2>Trabalhos anteriores</h2>
          <ul className="galeria">
            {p.portfolio!.map((f) => (
              <li key={f.id}>
                <a href={urlArquivo(f.id)} target="_blank" rel="noreferrer"><img src={urlArquivo(f.id)} alt={f.titulo ?? "Foto de trabalho"} loading="lazy" /></a>
                {f.titulo && <span>{f.titulo}</span>}
              </li>
            ))}
          </ul>
        </section>
      )}

      {(p.certificados?.length ?? 0) > 0 && (
        <section className="painel">
          <h2>Cursos e certificados</h2>
          <ul className="certificados">
            {p.certificados!.map((c, i) => (
              <li key={i}>
                <span aria-hidden="true">🎓</span>
                <div><b>{c.titulo}</b><small>{c.conferido ? "Conferido pelo Bikinho" : "Enviado pelo prestador · ainda não conferido pelo Bikinho"}</small></div>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="painel">
        <h2>Avaliações</h2>
        {(p.avaliacoes?.length ?? 0) === 0 ? <p className="sub">Ainda sem avaliações. Todo prestador começa assim.</p> : (
          <ul className="pp-avaliacoes">
            {p.avaliacoes!.map((a, i) => (
              <li key={i}>
                <span className="estrelas" aria-label={`${a.nota} de 5`}>{"★".repeat(a.nota ?? 0)}<i>{"★".repeat(5 - (a.nota ?? 0))}</i></span>
                {a.comentario && <p>{a.comentario}</p>}
                <small>{a.quando ? new Date(a.quando).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }) : ""}</small>
              </li>
            ))}
          </ul>
        )}
      </section>
    </article>
  );
}
