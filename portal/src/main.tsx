import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router";
import { App } from "./App";
import { ProvedorToast } from "./componentes/Toast";
import { ProvedorSessao } from "./sessao";
import "./estilos.css";

const qc = new QueryClient({
  defaultOptions: { queries: { staleTime: 15_000, retry: 1, refetchOnWindowFocus: true } },
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={qc}>
      <BrowserRouter>
        <ProvedorToast>
          <ProvedorSessao>
            <App />
          </ProvedorSessao>
        </ProvedorToast>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
);
