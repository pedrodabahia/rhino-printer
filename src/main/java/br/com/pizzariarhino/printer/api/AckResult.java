package br.com.pizzariarhino.printer.api;

/** Resultado de {@code POST /printer/jobs/{id}/printed}. */
public enum AckResult {
    /** 204: confirmado (ou já estava). */
    CONFIRMED,
    /** 404: trabalho não existe mais / é de outra loja — não adianta reenviar. */
    NOT_FOUND
}
