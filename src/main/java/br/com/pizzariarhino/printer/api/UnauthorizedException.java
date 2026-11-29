package br.com.pizzariarhino.printer.api;

/** A API respondeu 401: chave inválida, desativada ou revogada. */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException() {
        super("Chave inválida ou desativada", 401);
    }
}
