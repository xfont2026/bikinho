import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, dados } from "../api";
import { AvisoErro } from "../componentes/Erro";
import { Carregando } from "../componentes/Estado";
import { useToast } from "../componentes/Toast";
import { telefone } from "../formato";

const TIPO: Record<string, string> = { PRESTADOR: "Prestador", FORNECEDOR: "Contratante" };

export function AdminUsuarios() {
  const qc = useQueryClient();
  const toast = useToast();
  const q = useQuery({ queryKey: ["admin", "usuarios"], queryFn: () => dados(api.GET("/api/v1/admin/usuarios")) });
  const status = useMutation({
    mutationFn: (v: { id: string; status: "ATIVO" | "BLOQUEADO" }) =>
      dados(api.PUT("/api/v1/admin/usuarios/{id}/status", { params: { path: { id: v.id } }, body: { status: v.status } })),
    onSuccess: (_r, v) => { toast(v.status === "BLOQUEADO" ? "Usuário bloqueado." : "Usuário reativado."); qc.invalidateQueries({ queryKey: ["admin", "usuarios"] }); },
  });
  const l = q.data ?? [];

  return (
    <>
      <div className="cabeca"><h1>Usuários</h1><p className="sub">{l.length} cadastro{l.length === 1 ? "" : "s"} na plataforma.</p></div>
      <AvisoErro erro={q.error ?? status.error} />
      {q.isLoading ? <Carregando /> : (
        <div className="painel rolagem">
          <table className="empilha">
            <thead><tr><th>Nome</th><th>Tipo</th><th>Bairro</th><th>Telefone</th><th className="n">Raio</th><th className="n">Bicos</th><th>Situação</th><th className="n"><span className="sr">Ações</span></th></tr></thead>
            <tbody>
              {l.map((u) => (
                <tr key={u.id}>
                  <td data-l="Nome">{u.nome ?? <i className="sub">cadastro incompleto</i>}</td>
                  <td data-l="Tipo">{TIPO[u.tipo ?? ""] ?? "—"}</td>
                  <td data-l="Bairro">{u.bairro ?? "—"}</td>
                  <td data-l="Telefone" style={{ whiteSpace: "nowrap" }}>{telefone(u.telefone)}</td>
                  <td data-l="Raio" className="n">{u.raioKm != null ? `${u.raioKm} km` : "—"}</td>
                  <td data-l="Bicos" className="n">{u.bicos}</td>
                  <td data-l="Situação">{u.status === "ATIVO" ? "Ativo" : u.status === "BLOQUEADO" ? "Bloqueado" : u.status}</td>
                  <td data-l="" className="n">
                    {u.status === "ATIVO"
                      ? <button type="button" className="btn perigo sm" onClick={() => status.mutate({ id: u.id!, status: "BLOQUEADO" })}>Bloquear</button>
                      : <button type="button" className="btn contorno sm" onClick={() => status.mutate({ id: u.id!, status: "ATIVO" })}>Reativar</button>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
