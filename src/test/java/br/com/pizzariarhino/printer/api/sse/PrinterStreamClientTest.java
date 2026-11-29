package br.com.pizzariarhino.printer.api.sse;

import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.status.ConnectionState;
import br.com.pizzariarhino.printer.status.StatusHub;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Testa o cliente SSE contra um servidor HTTP local de verdade. */
class PrinterStreamClientTest {

    private HttpServer server;
    private PrinterStreamClient client;

    @AfterEach
    void tearDown() {
        if (client != null) client.shutdown();
        if (server != null) server.stop(0);
    }

    private String start(com.sun.net.httpserver.HttpHandler handler) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/printer/stream", handler);
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/api";
    }

    @Test
    void receivesPrintEventsAndSendsAuthAndParams() throws Exception {
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        String base = start(ex -> {
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            query.set(ex.getRequestURI().getQuery());
            ex.getResponseHeaders().add("Content-Type", "text/event-stream");
            ex.sendResponseHeaders(200, 0);
            OutputStream out = ex.getResponseBody();
            out.write(("event: ping\ndata: {\"at\":\"x\"}\n\n"
                    + "event: print\nid: 17\ndata: {\"jobId\":17,\"reason\":\"ACCEPTED\",\"ticket\":\"PEDIDO #12\\n\","
                    + "\"order\":{\"id\":12,\"customerName\":\"Maria\",\"novoCampo\":1}}\n\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            try {
                Thread.sleep(5000);
            } catch (InterruptedException ignored) {
            }
            ex.close();
        });

        List<PrintPayload> got = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(1);
        StatusHub hub = new StatusHub();
        client = new PrinterStreamClient(() -> new PrinterStreamClient.StreamParams(base, "rhp_test", 32, true),
                p -> {
                    got.add(p);
                    latch.countDown();
                }, hub);
        client.start();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(17, got.getFirst().jobId());
        assertEquals(12, got.getFirst().order().id());
        assertEquals("Bearer rhp_test", auth.get());
        assertEquals("width=32&ascii=1", query.get());
        assertEquals(ConnectionState.CONNECTED, hub.connection().state());
    }

    @Test
    void stopsRetryingOn401() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        String base = start(ex -> {
            calls.incrementAndGet();
            ex.sendResponseHeaders(401, -1);
            ex.close();
        });
        StatusHub hub = new StatusHub();
        CountDownLatch invalid = new CountDownLatch(1);
        hub.addListener(new StatusHub.Listener() {
            @Override
            public void connectionChanged(br.com.pizzariarhino.printer.status.ConnectionStatus s) {
                if (s.state() == ConnectionState.INVALID_KEY) invalid.countDown();
            }
        });
        client = new PrinterStreamClient(() -> new PrinterStreamClient.StreamParams(base, "rhp_bad", 48, false),
                p -> {
                }, hub, new Backoff(Duration.ofMillis(50), Duration.ofMillis(100), () -> 0.5), Clock.systemUTC());
        client.start();

        assertTrue(invalid.await(5, TimeUnit.SECONDS));
        Thread.sleep(500);
        assertEquals(1, calls.get(), "não deve tentar de novo depois do 401");
    }

    @Test
    void reconnectsWhenServerClosesStream() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        String base = start(ex -> {
            int n = calls.incrementAndGet();
            ex.sendResponseHeaders(200, 0);
            ex.getResponseBody().write(("event: print\nid: " + n + "\ndata: {\"jobId\":" + n + ",\"ticket\":\"x\"}\n\n")
                    .getBytes(StandardCharsets.UTF_8));
            ex.close(); // derruba a conexão
        });
        CountDownLatch two = new CountDownLatch(2);
        client = new PrinterStreamClient(() -> new PrinterStreamClient.StreamParams(base, "rhp_x", 48, false),
                p -> two.countDown(), new StatusHub(),
                new Backoff(Duration.ofMillis(50), Duration.ofMillis(100), () -> 0.5), Clock.systemUTC());
        client.start();
        assertTrue(two.await(5, TimeUnit.SECONDS));
        assertTrue(calls.get() >= 2);
    }
}
