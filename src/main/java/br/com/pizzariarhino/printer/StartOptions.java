package br.com.pizzariarhino.printer;

import java.util.Arrays;

/**
 * Opções de linha de comando.
 *
 * @param minimized aberta pelo início automático do Windows ({@code --minimized}): fica só na bandeja
 */
public record StartOptions(boolean minimized) {

    /** Lê os argumentos recebidos pelo executável. */
    public static StartOptions parse(String[] args) {
        return new StartOptions(Arrays.asList(args).contains("--minimized"));
    }
}
