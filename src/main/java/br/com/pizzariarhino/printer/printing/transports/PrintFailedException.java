package br.com.pizzariarhino.printer.printing.transports;

/** A impressão não aconteceu. A mensagem é para a equipe da loja ("Impressora offline", "Sem papel"…). */
public class PrintFailedException extends Exception {

    public PrintFailedException(String message) {
        super(message);
    }

    public PrintFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
