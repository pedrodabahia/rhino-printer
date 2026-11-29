package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/** Situação de impressão do pedido segundo a API. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPrintDto(String status, Instant printedAt, int printCount) {
}
