package br.com.pizzariarhino.printer.config;

import java.nio.charset.Charset;

/**
 * Página de código da impressora: o comando {@code ESC t n} e o charset Java que codifica o texto.
 * ASCII pede a comanda já sem acentos à API ({@code ascii=1}).
 */
public enum CodePage {
    CP850("CP850 (multilíngue)", 2, "IBM850"),
    CP860("CP860 (português)", 3, "IBM860"),
    ASCII("ASCII (sem acentos)", 0, "US-ASCII");

    private final String label;
    private final int escPosTable;
    private final String charsetName;

    CodePage(String label, int escPosTable, String charsetName) {
        this.label = label;
        this.escPosTable = escPosTable;
        this.charsetName = charsetName;
    }

    /** Número da tabela no comando {@code ESC t n}. */
    public int escPosTable() {
        return escPosTable;
    }

    /** Charset usado para transformar o texto em bytes. */
    public Charset charset() {
        return Charset.forName(charsetName);
    }

    /** Se a API deve mandar a comanda sem acentos. */
    public boolean asciiOnly() {
        return this == ASCII;
    }

    @Override
    public String toString() {
        return label;
    }
}
