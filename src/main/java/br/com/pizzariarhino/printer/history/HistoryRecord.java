package br.com.pizzariarhino.printer.history;

import java.time.Instant;

/**
 * Uma linha do histórico local: um trabalho de impressão e o mínimo do pedido para consultar e reimprimir.
 * Depois do prazo de retenção os dados pessoais são anonimizados e {@code ticket} fica nulo.
 */
public record HistoryRecord(
        long jobId,
        long orderId,
        String reason,
        String requestedBy,
        PrintStatus status,
        String failReason,
        int attempts,
        Instant receivedAt,
        Instant printedAt,
        Instant confirmedAt,
        String fulfillment,
        String source,
        String paymentMethod,
        Double total,
        String storeName,
        String customerName,
        String phone,
        String neighborhood,
        String street,
        String number,
        String complement,
        String pickupLocation,
        String notes,
        String ticket,
        Instant anonymizedAt
) {

    public boolean isReprint() {
        return "REPRINT".equals(reason);
    }

    /** Ainda precisa sair na impressora (recebido ou falhou). */
    public boolean isPending() {
        return status != PrintStatus.PRINTED;
    }

    /** "Entrega" / "Retirada". */
    public String fulfillmentLabel() {
        return "PICKUP".equals(fulfillment) ? "Retirada" : "DELIVERY".equals(fulfillment) ? "Entrega" : "-";
    }

    /** "Site" / "Balcão". */
    public String sourceLabel() {
        return "MANUAL".equals(source) ? "Balcão" : "SITE".equals(source) ? "Site" : "-";
    }

    /** "Automático" (ao aceitar) / "Ao chegar" / "Reimpressão". */
    public String reasonLabel() {
        if (isReprint()) return "Reimpressão";
        return "RECEIVED".equals(reason) ? "Ao chegar" : "Automático";
    }
}
