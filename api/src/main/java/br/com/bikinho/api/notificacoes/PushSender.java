package br.com.bikinho.api.notificacoes;

import java.util.List;

/** Entrega push para aparelhos. Devolve os tokens que o provedor recusou de vez (app desinstalado, token vencido). */
public interface PushSender {
    List<String> enviar(List<String> tokens, Push push);
}
