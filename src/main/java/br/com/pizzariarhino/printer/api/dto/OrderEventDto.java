package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/** Mudança de status do pedido. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEventDto(String status, Instant at, String userName) {
}
