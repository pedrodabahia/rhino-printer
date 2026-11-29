package br.com.pizzariarhino.printer.config;

/** Como as comandas chegam à impressora. */
public enum PrinterMode {
    /** Impressora instalada no Windows (USB, por exemplo), via spooler. */
    WINDOWS("USB (impressora instalada no Windows)"),
    /** Impressora de rede, por socket TCP (porta 9100). */
    NETWORK("Impressora de rede (IP)"),
    /** Grava as comandas em .txt: para testar sem impressora. */
    FILE("Arquivo .txt (teste, sem impressora)");

    private final String label;

    PrinterMode(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
