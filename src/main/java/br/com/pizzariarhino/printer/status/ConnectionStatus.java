package br.com.pizzariarhino.printer.status;

import java.time.Instant;

/**
 * Foto da conexão para as telas.
 *
 * @param nextRetryAt quando será a próxima tentativa (só em {@link ConnectionState#RECONNECTING})
 */
public record ConnectionStatus(ConnectionState state, String storeName, String printerName, Instant nextRetryAt) {

    public static ConnectionStatus of(ConnectionState state) {
        return new ConnectionStatus(state, null, null, null);
    }

    public ConnectionStatus withState(ConnectionState s, Instant retryAt) {
        return new ConnectionStatus(s, storeName, printerName, retryAt);
    }

    public ConnectionStatus withIdentity(String store, String printer) {
        return new ConnectionStatus(state, store, printer, nextRetryAt);
    }
}
