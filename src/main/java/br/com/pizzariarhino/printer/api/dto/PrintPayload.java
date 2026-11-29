package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Um trabalho de impressão (evento SSE {@code print} ou item de {@code GET /printer/jobs}).
 *
 * @param jobId       identificador do trabalho; é ele que se confirma
 * @param reason      {@code ACCEPTED} (pedido aceito), {@code RECEIVED} (chegou; loja imprime sem esperar o aceite)
 *                    ou {@code REPRINT} (Imprimir no painel)
 * @param requestedBy quem pediu a reimpressão
 * @param ticket      comanda pronta, linhas de {@code width} colunas separadas por {@code \n}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PrintPayload(long jobId, String reason, Instant createdAt, String requestedBy, String ticket, OrderDto order) {

    public boolean isReprint() {
        return "REPRINT".equals(reason);
    }
}
