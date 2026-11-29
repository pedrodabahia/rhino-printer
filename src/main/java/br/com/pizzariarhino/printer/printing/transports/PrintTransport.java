package br.com.pizzariarhino.printer.printing.transports;

import br.com.pizzariarhino.printer.printing.PrintDocument;

/** Leva os bytes até a impressora (spooler do Windows, socket de rede ou arquivo). */
public interface PrintTransport {

    /** Envia e só retorna quando a impressora aceitou; senão lança {@link PrintFailedException}. */
    void send(PrintDocument doc) throws PrintFailedException;
}
