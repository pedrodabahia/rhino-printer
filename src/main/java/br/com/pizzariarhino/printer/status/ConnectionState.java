package br.com.pizzariarhino.printer.status;

/** Situação da conexão com a API. */
public enum ConnectionState {
    /** Ainda não configurada (sem chave). */
    NO_KEY("Sem chave configurada"),
    CONNECTING("Conectando…"),
    CONNECTED("Conectado"),
    /** Caiu: sem rede ou API fora; tenta de novo sozinho. */
    RECONNECTING("Sem conexão, tentando de novo…"),
    /** 401: parou de tentar até trocarem a chave. */
    INVALID_KEY("Chave inválida ou desativada"),
    STOPPED("Desconectado");

    private final String label;

    ConnectionState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
