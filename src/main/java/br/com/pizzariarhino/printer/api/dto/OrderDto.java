package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** O pedido dentro do {@link PrintPayload}. Campos novos da API são ignorados. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderDto(
        long id,
        String status,
        /* SITE ou MANUAL (balcão/telefone) */
        String source,
        /* DELIVERY ou PICKUP */
        String fulfillment,
        String customerName,
        String phone,
        String neighborhood,
        String street,
        String number,
        String complement,
        String pickupLocation,
        /* CREDIT | DEBIT | PIX | CASH | null */
        String paymentMethod,
        String notes,
        BigDecimal total,
        boolean hasPendingPrices,
        Long storeId,
        String storeName,
        String createdByName,
        Instant createdAt,
        Instant updatedAt,
        List<OrderItemDto> items,
        List<OrderEventDto> events,
        OrderPrintDto print
) {
}
