package br.com.pizzariarhino.printer.api.sse;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SseParserTest {

    private final List<SseEvent> events = new ArrayList<>();
    private final SseParser parser = new SseParser(events::add);

    private void feed(String... lines) {
        for (String l : lines) parser.accept(l);
    }

    @Test
    void parsesPrintAndPingEvents() {
        feed("event: print", "id: 17", "data: {\"jobId\":17}", "",
                "event: ping", "data: {\"at\":\"2026-11-29T14:50:00.000Z\"}", "");
        assertEquals(2, events.size());
        assertEquals(new SseEvent("print", "17", "{\"jobId\":17}"), events.get(0));
        assertEquals("ping", events.get(1).event());
    }

    @Test
    void joinsMultipleDataLinesAndHandlesCrLf() {
        feed("data: linha1\r", "data:linha2\r", "\r");
        assertEquals(1, events.size());
        assertEquals("message", events.getFirst().event());
        assertEquals("linha1\nlinha2", events.getFirst().data());
    }

    @Test
    void ignoresCommentsAndEmptyBlocks() {
        feed(": keep-alive", "", "", "retry: 3000", "");
        assertEquals(0, events.size());
    }

    @Test
    void doesNotEmitUntilBlankLine() {
        feed("event: print", "id: 1", "data: {}");
        assertEquals(0, events.size());
        feed("");
        assertEquals(1, events.size());
    }

    @Test
    void fieldsDoNotLeakBetweenEvents() {
        feed("event: print", "id: 5", "data: a", "", "data: b", "");
        assertEquals("message", events.get(1).event());
        assertEquals(null, events.get(1).id());
    }
}
