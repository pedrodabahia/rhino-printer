package br.com.pizzariarhino.printer.api.sse;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Espera entre reconexões: 2 s, 4 s, 8 s… até 60 s, com jitter de ±20 % para várias lojas
 * não reconectarem todas no mesmo instante. {@link #reset()} volta ao início após conectar.
 */
public class Backoff {

    private final long baseMillis;
    private final long maxMillis;
    private final DoubleSupplier random;
    private int attempt;

    public Backoff() {
        this(Duration.ofSeconds(2), Duration.ofSeconds(60), () -> ThreadLocalRandom.current().nextDouble());
    }

    public Backoff(Duration base, Duration max, DoubleSupplier random) {
        this.baseMillis = base.toMillis();
        this.maxMillis = max.toMillis();
        this.random = random;
    }

    /** Próxima espera (e avança a contagem). */
    public synchronized Duration next() {
        long exp = baseMillis << Math.min(attempt, 20);
        long capped = Math.min(exp, maxMillis);
        attempt++;
        double jitter = 0.8 + 0.4 * random.getAsDouble(); // 0,8 a 1,2
        return Duration.ofMillis(Math.min(maxMillis, Math.round(capped * jitter)));
    }

    /** Conectou: a próxima queda volta a esperar 2 s. */
    public synchronized void reset() {
        attempt = 0;
    }
}
