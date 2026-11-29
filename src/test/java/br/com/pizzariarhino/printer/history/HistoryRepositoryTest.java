package br.com.pizzariarhino.printer.history;

import br.com.pizzariarhino.printer.jobs.AckRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HistoryRepositoryTest {

    @TempDir
    Path dir;
    private Database db;
    private HistoryRepository repo;

    public static HistoryRecord record(long jobId, long orderId, Instant at) {
        return new HistoryRecord(jobId, orderId, "ACCEPTED", null, PrintStatus.RECEIVED, null, 0, at, null, null,
                "DELIVERY", "SITE", "PIX", 155.0, "Uberaba", "Maria da Silva", "41999998888", "Uberaba", "Rua X", "10",
                "ap 2", null, "sem cebola", "PEDIDO #" + orderId + "\n", null);
    }

    @BeforeEach
    void setUp() {
        db = new Database(dir.resolve("t.db"));
        repo = new HistoryRepository(db, ZoneOffset.UTC);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void insertIsIdempotentByJobId() {
        Instant now = Instant.parse("2026-11-29T12:00:00Z");
        assertTrue(repo.insertIfAbsent(record(1, 10, now)));
        assertFalse(repo.insertIfAbsent(record(1, 99, now)));
        assertEquals(10, repo.find(1).orElseThrow().orderId());
    }

    @Test
    void markPrintedQueuesAckInSameTransaction() {
        Instant now = Instant.parse("2026-11-29T12:00:00Z");
        repo.insertIfAbsent(record(1, 10, now));
        repo.markPrintedAndQueueAck(1, now);
        assertEquals(PrintStatus.PRINTED, repo.find(1).orElseThrow().status());
        assertEquals(List.of(1L), new AckRepository(db).pending());
    }

    @Test
    void failedThenPendingInArrivalOrder() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        repo.insertIfAbsent(record(2, 20, t.plusSeconds(10)));
        repo.insertIfAbsent(record(1, 10, t));
        repo.insertIfAbsent(record(3, 30, t.plusSeconds(20)));
        repo.markFailed(1, "Impressora sem papel");
        repo.markPrintedAndQueueAck(3, t);
        List<HistoryRecord> pending = repo.pending(t.minusSeconds(1));
        assertEquals(List.of(1L, 2L), pending.stream().map(HistoryRecord::jobId).toList());
        assertEquals("Impressora sem papel", pending.getFirst().failReason());
    }

    @Test
    void searchFiltersByOrderDateAndStatus() {
        repo.insertIfAbsent(record(1, 10, Instant.parse("2026-11-28T12:00:00Z")));
        repo.insertIfAbsent(record(2, 20, Instant.parse("2026-11-29T12:00:00Z")));
        repo.markPrintedAndQueueAck(2, Instant.parse("2026-11-29T12:00:01Z"));
        assertEquals(2, repo.search(HistoryFilter.all()).size());
        assertEquals(20, repo.search(new HistoryFilter(20L, null, null, null, 10)).getFirst().orderId());
        LocalDate d = LocalDate.of(2026, 11, 29);
        assertEquals(1, repo.search(new HistoryFilter(null, d, d, null, 10)).size());
        assertEquals(1, repo.search(new HistoryFilter(null, null, null, PrintStatus.RECEIVED, 10)).size());
    }

    @Test
    void countsPrintedSinceAndLastPrinted() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        repo.insertIfAbsent(record(1, 10, t));
        repo.insertIfAbsent(record(2, 20, t));
        repo.markPrintedAndQueueAck(1, t.plusSeconds(1));
        repo.markPrintedAndQueueAck(2, t.plusSeconds(2));
        assertEquals(2, repo.countPrintedSince(t));
        assertEquals(20, repo.lastPrinted().orElseThrow().orderId());
    }

    @Test
    void anonymizesOldRecordsAndDeletesLater() {
        Instant now = Instant.parse("2026-11-29T12:00:00Z");
        repo.insertIfAbsent(record(1, 10, now.minus(Duration.ofDays(8))));
        repo.insertIfAbsent(record(2, 20, now));
        assertEquals(1, repo.anonymizeReceivedBefore(now.minus(Duration.ofDays(7)), now));

        HistoryRecord a = repo.find(1).orElseThrow();
        assertEquals("M. D. S.", a.customerName());
        assertEquals("****8888", a.phone());
        assertNull(a.street());
        assertNull(a.notes());
        assertNull(a.ticket());
        assertEquals(155.0, a.total());
        assertEquals("Maria da Silva", repo.find(2).orElseThrow().customerName());

        assertEquals(0, repo.deleteAnonymizedBefore(now.minus(Duration.ofDays(90))));
        assertEquals(1, repo.deleteAnonymizedBefore(now.plus(Duration.ofDays(91))));
        assertTrue(repo.find(1).isEmpty());
    }

    @Test
    void findsCustomerByPhoneOrName() {
        Instant t = Instant.parse("2026-11-29T12:00:00Z");
        repo.insertIfAbsent(record(1, 10, t));
        assertEquals(1, repo.findByCustomer("(41) 99999-8888").size());
        assertEquals(1, repo.findByCustomer("maria").size());
        assertEquals(0, repo.findByCustomer("João").size());
        assertEquals(0, repo.findByCustomer("  ").size());
    }
}
