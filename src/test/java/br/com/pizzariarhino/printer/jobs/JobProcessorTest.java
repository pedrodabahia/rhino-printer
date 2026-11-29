package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.api.AckResult;
import br.com.pizzariarhino.printer.api.Json;
import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.config.SettingsStore;
import br.com.pizzariarhino.printer.history.Database;
import br.com.pizzariarhino.printer.history.HistoryRepository;
import br.com.pizzariarhino.printer.history.HistoryService;
import br.com.pizzariarhino.printer.history.PrintStatus;
import br.com.pizzariarhino.printer.printing.transports.PrintFailedException;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Fluxo recebe → imprime → confirma, com impressora e API falsas. */
class JobProcessorTest {

    @TempDir
    Path dir;
    private Database db;
    private HistoryService history;
    private AckRepository ackRepo;
    private JobProcessor jobs;
    private SettingsStore settings;
    private final List<String> printed = new ArrayList<>();
    private boolean printerOn = true;

    @BeforeEach
    void setUp() {
        db = new Database(dir.resolve("t.db"));
        HistoryRepository repo = new HistoryRepository(db);
        history = new HistoryService(repo, Clock.systemUTC());
        ackRepo = new AckRepository(db);
        settings = new SettingsStore(dir.resolve("settings.json"));
        AckQueue acks = new AckQueue(ackRepo, repo, id -> AckResult.CONFIRMED, Clock.systemUTC());
        jobs = new JobProcessor(history, acks, (title, ticket) -> {
            if (!printerOn) throw new PrintFailedException("Impressora desligada, offline ou com erro");
            printed.add(title);
        }, settings, new StatusHub(), Clock.systemUTC());
    }

    @AfterEach
    void tearDown() {
        jobs.shutdown();
        db.close();
    }

    private static PrintPayload payload(long jobId, long orderId) throws Exception {
        return Json.mapper().readValue("""
                {"jobId":%d,"reason":"ACCEPTED","createdAt":"2026-11-29T22:41:10.000Z","ticket":"PEDIDO #%d\\n",
                 "order":{"id":%d,"source":"SITE","fulfillment":"DELIVERY","customerName":"Maria","total":155.0,
                          "items":[{"name":"Pizza","quantity":1,"unitPrice":76.0}],"campoNovo":true}}
                """.formatted(jobId, orderId, orderId), PrintPayload.class);
    }

    @Test
    void printsOnceEvenIfEventArrivesTwice() throws Exception {
        jobs.handle(payload(1, 10));
        jobs.handle(payload(1, 10));
        assertEquals(List.of("Pedido #10"), printed);
        assertEquals(PrintStatus.PRINTED, history.find(1).orElseThrow().status());
    }

    @Test
    void failureIsRecordedNotConfirmedAndRetriedInOrder() throws Exception {
        printerOn = false;
        jobs.handle(payload(1, 10));
        jobs.handle(payload(2, 20));
        assertEquals(PrintStatus.FAILED, history.find(1).orElseThrow().status());
        assertEquals(PrintStatus.RECEIVED, history.find(2).orElseThrow().status(), "não pula o que falhou");
        assertEquals(0, ackRepo.size(), "falha não confirma");

        printerOn = true;
        jobs.handle(payload(3, 30)); // chega um novo: sai tudo, na ordem
        assertEquals(List.of("Pedido #10", "Pedido #20", "Pedido #30"), printed);
    }

    @Test
    void pausedKeepsJobsAndPrintsOnResume() throws Exception {
        settings.update(s -> s.autoPrint = false);
        jobs.handle(payload(1, 10));
        assertEquals(List.of(), printed);
        assertEquals(PrintStatus.RECEIVED, history.find(1).orElseThrow().status());
        settings.update(s -> s.autoPrint = true);
        jobs.handle(payload(1, 10)); // reenvio da API ao reconectar
        assertEquals(List.of("Pedido #10"), printed);
    }
}
