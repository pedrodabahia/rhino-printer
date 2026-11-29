package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** Item do pedido. {@code unitPrice} nulo = preço a confirmar. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderItemDto(String name, String description, int quantity, BigDecimal unitPrice) {
}
