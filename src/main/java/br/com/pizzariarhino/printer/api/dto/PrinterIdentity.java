package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Resposta de {@code GET /printer/me}: qual impressora é esta chave, de qual loja e as configurações da loja.
 * {@code settings} é nulo em versões da API anteriores à opção "imprimir ao chegar".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PrinterIdentity(NamedRef printer, NamedRef store, RemotePrinterSettings settings) {

    /** Quando a loja imprime, segundo a API (nulo se a API não informou). */
    public br.com.pizzariarhino.printer.config.PrintTrigger printTrigger() {
        return settings == null ? null : settings.printTrigger();
    }


    /** "Conectado à loja Uberaba (impressora Cozinha)". */
    public String describe() {
        return "Conectado à loja " + store.name() + " (impressora " + printer.name() + ")";
    }
}
