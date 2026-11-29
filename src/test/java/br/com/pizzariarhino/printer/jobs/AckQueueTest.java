package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.api.AckResult;
import br.com.pizzariarhino.printer.api.ApiException;
import br.com.pizzariarhino.printer.history.Database;
import br.com.pizzariarhino.printer.history.HistoryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AckQueueTest {

    @TempDir
    Path dir;
    private Database db;
    private AckRepository acks;
    private HistoryRepository history;

    /** API falsa: responde conforme o mapa; sem entrada = falha de rede. */
    private final Map<Long, AckResult> responses = new ConcurrentHashMap<>();
    private final List<Long> calls = new ArrayList<>();
    private final AckSender sender = jobId -> {
        calls.add(jobId);
        AckResult r = responses.get(jobId);
        if (r == null) throw new ApiException("Sem conexão com a API", -1);
        return r;
    };

    @BeforeEach
    void setUp() {
        db = new Database(dir.resolve("t.db"));
        acks = new AckRepository(db);
        history = new HistoryRepository(db);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void keepsPendingWhileOfflineAndSendsInOrderLater() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        history.insertIfAbsent(br.com.pizzariarhino.printer.history.HistoryRepositoryTest.record(1, 10, t));
        acks.add(1, t);
        acks.add(2, t.plusSeconds(1));
        AckQueue q = new AckQueue(acks, history, sender, Clock.systemUTC());

        assertEquals(0, q.flush());
        assertEquals(List.of(1L), calls, "para na primeira falha de rede");
        assertEquals(2, q.size());

        responses.put(1L, AckResult.CONFIRMED);
        responses.put(2L, AckResult.NOT_FOUND);
        assertEquals(2, q.flush());
        assertEquals(0, q.size());
        assertNotNull(history.find(1).orElseThrow().confirmedAt());
    }

    @Test
    void survivesRestart() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        acks.add(7, t);
        db.close();
        db = new Database(dir.resolve("t.db"));
        AckQueue q = new AckQueue(new AckRepository(db), new HistoryRepository(db), sender, Clock.systemUTC());
        responses.put(7L, AckResult.CONFIRMED);
        assertEquals(1, q.flush());
    }

    @Test
    void duplicateEnqueueKeepsOneEntry() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        acks.add(3, t);
        acks.add(3, t);
        assertEquals(1, acks.size());
    }
}
