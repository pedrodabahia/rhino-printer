package br.com.pizzariarhino.printer.api.sse;

import java.util.function.Consumer;

/**
 * Lê o formato {@code text/event-stream} linha a linha e entrega um {@link SseEvent} a cada linha em branco.
 * Segue a especificação: comentários começam com ':'; "campo: valor" (um espaço após ':' é descartado);
 * várias linhas {@code data:} viram uma só, separadas por {@code \n}. Não é thread-safe.
 */
public class SseParser {

    private final Consumer<SseEvent> sink;
    private String event;
    private String id;
    private StringBuilder data;

    public SseParser(Consumer<SseEvent> sink) {
        this.sink = sink;
    }

    /** Processa uma linha (sem o terminador de linha). */
    public void accept(String rawLine) {
        String line = rawLine.endsWith("\r") ? rawLine.substring(0, rawLine.length() - 1) : rawLine;
        if (line.isEmpty()) {
            dispatch();
            return;
        }
        if (line.startsWith(":")) return; // comentário / keep-alive

        int colon = line.indexOf(':');
        String field = colon < 0 ? line : line.substring(0, colon);
        String value = colon < 0 ? "" : line.substring(colon + 1);
        if (value.startsWith(" ")) value = value.substring(1);

        switch (field) {
            case "event" -> event = value;
            case "id" -> id = value;
            case "data" -> {
                if (data == null) data = new StringBuilder(value);
                else data.append('\n').append(value);
            }
            default -> {
                // "retry" e campos desconhecidos: ignorados
            }
        }
    }

    private void dispatch() {
        if (data != null || event != null) {
            sink.accept(new SseEvent(event == null ? "message" : event, id, data == null ? "" : data.toString()));
        }
        event = null;
        id = null;
        data = null;
    }
}
