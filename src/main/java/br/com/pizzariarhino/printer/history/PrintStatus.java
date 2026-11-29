package br.com.pizzariarhino.printer.history;

/** Situação de um trabalho no histórico local. */
public enum PrintStatus {
    /** Chegou e ainda não foi impresso (ou impressão pausada). */
    RECEIVED("Recebido"),
    PRINTED("Impresso"),
    FAILED("Falhou");

    private final String label;

    PrintStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
