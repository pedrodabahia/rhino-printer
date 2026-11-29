package br.com.pizzariarhino.printer.api;

/** Falha ao falar com a API (rede, servidor fora, resposta inesperada). A mensagem não traz dados pessoais. */
public class ApiException extends Exception {

    private final int status;

    public ApiException(String message, int status) {
        super(message);
        this.status = status;
    }

    public ApiException(String message, Throwable cause) {
        super(message, cause);
        this.status = -1;
    }

    /** Código HTTP, ou -1 se nem houve resposta. */
    public int status() {
        return status;
    }
}
