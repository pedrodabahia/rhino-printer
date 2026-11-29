package br.com.pizzariarhino.printer.api.sse;

import br.com.pizzariarhino.printer.api.ApiClient;
import br.com.pizzariarhino.printer.api.Json;
import br.com.pizzariarhino.printer.api.UnauthorizedException;
import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.status.ConnectionState;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Mantém aberta a conexão SSE {@code GET /printer/stream} numa virtual thread.
 * <ul>
 *   <li>watchdog: 60 s sem nada (nem {@code ping}) = conexão morta, reconecta;</li>
 *   <li>queda/erro: espera o {@link Backoff} (2 s, 4 s… 60 s) e tenta de novo;</li>
 *   <li>401: para de tentar e publica {@link ConnectionState#INVALID_KEY}.</li>
 * </ul>
 * Cada conexão usa um {@link HttpClient} próprio, fechado com {@code shutdownNow()} para interromper a leitura.
 */
public class PrinterStreamClient {

    private static final Logger log = LoggerFactory.getLogger(PrinterStreamClient.class);
    private static final Duration WATCHDOG = Duration.ofSeconds(60);

    /** Parâmetros que vão na URL do stream. */
    public record StreamParams(String baseUrl, String key, int width, boolean ascii) {
    }

    private final Supplier<StreamParams> params;
    private final StreamListener listener;
    private final StatusHub status;
    private final Backoff backoff;
    private final Clock clock;
    private final ScheduledExecutorService watchdog;

    private final Object lock = new Object();
    private volatile boolean running;
    private volatile Thread worker;
    private volatile HttpClient currentClient;
    private volatile Instant lastActivity;
    private volatile boolean connected;

    public PrinterStreamClient(Supplier<StreamParams> params, StreamListener listener, StatusHub status) {
        this(params, listener, status, new Backoff(), Clock.systemUTC());
    }

    public PrinterStreamClient(Supplier<StreamParams> params, StreamListener listener, StatusHub status,
                               Backoff backoff, Clock clock) {
        this.params = params;
        this.listener = listener;
        this.status = status;
        this.backoff = backoff;
        this.clock = clock;
        this.watchdog = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("sse-watchdog").factory());
        this.watchdog.scheduleAtFixedRate(this::checkWatchdog, 5, 5, TimeUnit.SECONDS);
    }

    /** Começa a conectar (se já estiver rodando, não faz nada). */
    public void start() {
        synchronized (lock) {
            if (running) return;
            running = true;
            backoff.reset();
            Thread t = Thread.ofVirtual().name("sse-stream").unstarted(this::loop);
            worker = t;
            t.start();
        }
    }

    /** Fecha o stream e para de reconectar. */
    public void stop() {
        Thread w;
        synchronized (lock) {
            running = false;
            w = worker;
            worker = null;
        }
        abortCurrent(w);
        if (w != null) {
            try {
                w.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Botão "Reconectar agora": derruba a conexão atual e conecta de novo na hora (também sai do estado 401). */
    public void reconnectNow() {
        stop();
        start();
    }

    /** Encerramento da aplicação. */
    public void shutdown() {
        stop();
        watchdog.shutdownNow();
        status.publishConnection(status.connection().withState(ConnectionState.STOPPED, null));
    }

    private void loop() {
        while (active()) {
            try {
                status.publishConnection(status.connection().withState(ConnectionState.CONNECTING, null));
                connectAndRead();
                if (active()) log.info("Stream encerrado pela API; reconectando");
            } catch (UnauthorizedException e) {
                log.warn("Stream: 401 (chave inválida ou desativada); parando de tentar");
                synchronized (lock) {
                    if (worker == Thread.currentThread()) running = false;
                }
                status.publishConnection(status.connection().withState(ConnectionState.INVALID_KEY, null));
                return;
            } catch (Exception e) {
                if (active()) log.info("Stream sem conexão: {}", e.getClass().getSimpleName());
            } finally {
                connected = false;
                Thread.interrupted(); // limpa interrupção do watchdog
            }
            if (!active()) return;

            Duration wait = backoff.next();
            status.publishConnection(status.connection().withState(ConnectionState.RECONNECTING, clock.instant().plus(wait)));
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                if (!active()) return;
            }
        }
    }

    /** Este worker ainda é o atual (um stop()+start() rápido cria outro e este deve sair). */
    private boolean active() {
        return running && worker == Thread.currentThread();
    }

    private void connectAndRead() throws Exception {
        StreamParams p = params.get();
        if (p.key() == null || p.key().isBlank()) {
            throw new UnauthorizedException();
        }
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        currentClient = client;
        try {
            String path = "/printer/stream?width=" + p.width() + "&ascii=" + (p.ascii() ? 1 : 0);
            HttpRequest req = ApiClient.request(p.baseUrl(), p.key(), path)
                    .header("Accept", "text/event-stream")
                    .header("Cache-Control", "no-cache")
                    .GET().build();
            HttpResponse<Stream<String>> res = client.send(req, HttpResponse.BodyHandlers.ofLines());
            if (res.statusCode() == 401) {
                res.body().close();
                throw new UnauthorizedException();
            }
            if (res.statusCode() != 200) {
                res.body().close();
                throw new IOException("HTTP " + res.statusCode());
            }
            onOpen();
            SseParser parser = new SseParser(this::onEvent);
            try (Stream<String> lines = res.body()) {
                lines.forEach(line -> {
                    lastActivity = clock.instant();
                    parser.accept(line);
                });
            }
        } finally {
            currentClient = null;
            client.shutdownNow();
        }
    }

    private void onOpen() {
        lastActivity = clock.instant();
        connected = true;
        backoff.reset();
        status.publishConnection(status.connection().withState(ConnectionState.CONNECTED, null));
        log.info("Stream conectado");
        try {
            listener.onConnected();
        } catch (RuntimeException e) {
            log.warn("Erro no onConnected", e);
        }
    }

    private void onEvent(SseEvent e) {
        if (!"print".equals(e.event())) return; // ping e outros só mantêm a conexão viva
        try {
            PrintPayload payload = Json.mapper().readValue(e.data(), PrintPayload.class);
            log.info("Recebido trabalho jobId={} pedido={}", payload.jobId(), payload.order() == null ? "?" : payload.order().id());
            listener.onPrint(payload);
        } catch (IOException ex) {
            log.warn("Evento print ilegível (id={})", e.id());
        }
    }

    private void checkWatchdog() {
        Instant last = lastActivity;
        if (connected && last != null && Duration.between(last, clock.instant()).compareTo(WATCHDOG) > 0) {
            log.warn("Nada recebido em {} s: conexão considerada morta", WATCHDOG.toSeconds());
            connected = false;
            abortCurrent(worker);
        }
    }

    private void abortCurrent(Thread w) {
        HttpClient c = currentClient;
        if (c != null) c.shutdownNow();
        if (w != null) w.interrupt();
    }
}
