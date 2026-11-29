package br.com.pizzariarhino.printer.api.dto;

import br.com.pizzariarhino.printer.config.PrintTrigger;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Configurações da loja guardadas na API ({@code settings} de {@code /printer/me}; corpo de {@code PUT /printer/settings}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RemotePrinterSettings(PrintTrigger printTrigger) {
}
