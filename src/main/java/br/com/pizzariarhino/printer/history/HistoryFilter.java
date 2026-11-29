package br.com.pizzariarhino.printer.history;

import java.time.LocalDate;

/**
 * Filtro da tela de histórico. Campos nulos = sem filtro.
 *
 * @param orderId número do pedido
 * @param from    data inicial (inclusive, fuso do computador)
 * @param to      data final (inclusive)
 */
public record HistoryFilter(Long orderId, LocalDate from, LocalDate to, PrintStatus status, int limit) {

    public static HistoryFilter all() {
        return new HistoryFilter(null, null, null, null, 500);
    }
}
