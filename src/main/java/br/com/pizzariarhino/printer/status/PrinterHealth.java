package br.com.pizzariarhino.printer.status;

/**
 * Situação da impressora: pronta, ou com erro e o motivo (sem dados de cliente).
 */
public record PrinterHealth(boolean ok, String message) {

    public static PrinterHealth ready() {
        return new PrinterHealth(true, "Pronta");
    }

    public static PrinterHealth error(String reason) {
        return new PrinterHealth(false, reason);
    }
}
