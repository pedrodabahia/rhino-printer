package br.com.pizzariarhino.printer.api.sse;

import br.com.pizzariarhino.printer.api.dto.PrintPayload;

/** Quem consome o stream da impressora. */
public interface StreamListener {

    /** Chegou um pedido para imprimir. Deve retornar rápido (enfileirar). */
    void onPrint(PrintPayload payload);

    /** A conexão acabou de abrir (bom momento para reenviar confirmações pendentes). */
    default void onConnected() {
    }
}
