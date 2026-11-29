package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.api.AckResult;
import br.com.pizzariarhino.printer.api.ApiException;

/** Quem envia a confirmação à API (o {@code ApiClient}; nos testes, um falso). */
@FunctionalInterface
public interface AckSender {

    AckResult confirmPrinted(long jobId) throws ApiException;
}
