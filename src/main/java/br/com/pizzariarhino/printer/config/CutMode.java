package br.com.pizzariarhino.printer.config;

/** Corte do papel no fim da comanda ({@code GS V}). */
public enum CutMode {
    PARTIAL("Corte parcial"),
    FULL("Corte total"),
    NONE("Sem corte");

    private final String label;

    CutMode(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
