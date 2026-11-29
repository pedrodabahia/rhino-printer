package br.com.pizzariarhino.printer.api.sse;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackoffTest {

    @Test
    void doublesUpToSixtySecondsWithoutJitter() {
        Backoff b = new Backoff(Duration.ofSeconds(2), Duration.ofSeconds(60), () -> 0.5); // jitter 1.0
        assertEquals(2, b.next().toSeconds());
        assertEquals(4, b.next().toSeconds());
        assertEquals(8, b.next().toSeconds());
        assertEquals(16, b.next().toSeconds());
        assertEquals(32, b.next().toSeconds());
        assertEquals(60, b.next().toSeconds());
        assertEquals(60, b.next().toSeconds());
        b.reset();
        assertEquals(2, b.next().toSeconds());
    }

    @Test
    void jitterStaysWithinTwentyPercentAndUnderMax() {
        Backoff low = new Backoff(Duration.ofSeconds(2), Duration.ofSeconds(60), () -> 0.0);
        Backoff high = new Backoff(Duration.ofSeconds(2), Duration.ofSeconds(60), () -> 1.0);
        assertEquals(1600, low.next().toMillis());
        assertEquals(2400, high.next().toMillis());
        for (int i = 0; i < 10; i++) assertTrue(high.next().toMillis() <= 60_000);
    }
}
