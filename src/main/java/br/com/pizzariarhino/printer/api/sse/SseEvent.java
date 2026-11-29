package br.com.pizzariarhino.printer.api.sse;

/**
 * Um evento SSE já montado.
 *
 * @param event nome ({@code print}, {@code ping}); "message" se o bloco não tiver {@code event:}
 * @param id    valor de {@code id:} (para {@code print}, o jobId)
 * @param data  linhas {@code data:} unidas por {@code \n}
 */
public record SseEvent(String event, String id, String data) {
}
