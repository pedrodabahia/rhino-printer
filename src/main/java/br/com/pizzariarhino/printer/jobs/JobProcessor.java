package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.api.sse.StreamListener;
import br.com.pizzariarhino.printer.config.SettingsStore;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.history.HistoryService;
import br.com.pizzariarhino.printer.history.PrintStatus;
import br.com.pizzariarhino.printer.printing.transports.PrintFailedException;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Recebe → imprime → confirma. Tudo numa fila de uma thread só, para as comandas saírem uma por vez e em ordem.
 * <ol>
 *   <li>jobId já impresso no SQLite? Não imprime de novo, só reenvia a confirmação;</li>
 *   <li>senão grava como {@link PrintStatus#RECEIVED} e imprime os pendentes em ordem de chegada;</li>
 *   <li>deu certo: {@link PrintStatus#PRINTED} + confirmação na {@link AckQueue};</li>
 *   <li>deu errado: {@link PrintStatus#FAILED} com o motivo, alerta, e nova tentativa a cada 30 s.</li>
 * </ol>
 */
public class JobProcessor implements StreamListener {

    private static final Logger log = LoggerFactory.getLogger(JobProcessor.class);

    /** Quem imprime uma comanda (o {@code PrinterService}; nos testes, um falso). */
    @FunctionalInterface
    public interface TicketPrinter {
        void print(String title, String ticket) throws PrintFailedException;
    }

    private final HistoryService history;
    private final AckQueue acks;
    private final TicketPrinter printer;
    private final SettingsStore settings;
    private final StatusHub status;
    private final Clock clock;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("print-jobs").factory());
    private final Set<Long> alerted = new HashSet<>();
    private ScheduledExecutorService retryTimer;

    public JobProcessor(HistoryService history, AckQueue acks, TicketPrinter printer, SettingsStore settings,
                        StatusHub status, Clock clock) {
        this.history = history;
        this.acks = acks;
        this.printer = printer;
        this.settings = settings;
        this.status = status;
        this.clock = clock;
    }

    /** Liga a nova tentativa automática (30 s) dos que falharam e imprime o que ficou pendente de antes. */
    public void start() {
        retryTimer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("print-retry").factory());
        retryTimer.scheduleWithFixedDelay(this::retryPending, 3, 30, TimeUnit.SECONDS);
    }

    @Override
    public void onPrint(PrintPayload payload) {
        submit(() -> handle(payload));
    }

    @Override
    public void onConnected() {
        acks.flushAsync();
    }

    /** Processa um trabalho recebido (roda na fila). Público para os testes. */
    public void handle(PrintPayload p) {
        Optional<HistoryRecord> existing = history.find(p.jobId());
        if (existing.isPresent() && existing.get().status() == PrintStatus.PRINTED) {
            log.info("jobId={} já impresso aqui: só reenviando a confirmação", p.jobId());
            acks.enqueue(p.jobId());
            return;
        }
        if (existing.isEmpty()) {
            history.repository().insertIfAbsent(history.fromPayload(p));
            status.publishHistoryChanged();
        }
        drain();
    }

    /** Imprime, em ordem de chegada, tudo que está pendente. Para na primeira falha. */
    private void drain() {
        if (isPaused()) return;
        for (HistoryRecord r : history.pending()) {
            // relê: pode ter sido impresso por um evento duplicado anterior
            Optional<HistoryRecord> fresh = history.find(r.jobId());
            if (fresh.isEmpty() || fresh.get().status() == PrintStatus.PRINTED) continue;
            if (!printOne(fresh.get())) return;
        }
    }

    private boolean printOne(HistoryRecord r) {
        try {
            printer.print("Pedido #" + r.orderId(), r.ticket());
            history.repository().markPrintedAndQueueAck(r.jobId(), clock.instant());
            alerted.remove(r.jobId());
            log.info("Impresso pedido={} jobId={}", r.orderId(), r.jobId());
            status.publishHistoryChanged();
            acks.flushAsync();
            return true;
        } catch (PrintFailedException e) {
            history.repository().markFailed(r.jobId(), e.getMessage());
            log.warn("Falhou pedido={} jobId={}: {}", r.orderId(), r.jobId(), e.getMessage());
            status.publishHistoryChanged();
            if (alerted.add(r.jobId())) {
                status.publishAlert("Falha ao imprimir o pedido #" + r.orderId(), e.getMessage() + ". Tentando de novo a cada 30 s.");
            }
            return false;
        }
    }

    /** Nova tentativa dos pendentes (timer de 30 s e botão "Tentar de novo"). */
    public void retryPending() {
        submit(this::drain);
    }

    /** Reimpressão local pelo histórico: usa a comanda guardada, sem falar com a API. */
    public CompletableFuture<Void> reprintLocal(HistoryRecord r) {
        CompletableFuture<Void> result = new CompletableFuture<>();
        if (r.ticket() == null) {
            result.completeExceptionally(new PrintFailedException("Comanda não está mais guardada (prazo de retenção)"));
            return result;
        }
        submit(() -> {
            try {
                printer.print("Pedido #" + r.orderId() + " (reimpressão)", r.ticket());
                log.info("Reimpressão local pedido={} jobId={}", r.orderId(), r.jobId());
                result.complete(null);
            } catch (PrintFailedException e) {
                result.completeExceptionally(e);
            }
        });
        return result;
    }

    /** Pausar/retomar a impressão automática. Ao retomar, imprime o que acumulou. */
    public void setPaused(boolean paused) {
        settings.update(s -> s.autoPrint = !paused);
        status.publishPaused(paused);
        log.info(paused ? "Impressão pausada" : "Impressão retomada");
        if (!paused) retryPending();
    }

    public boolean isPaused() {
        return !settings.get().autoPrint;
    }

    private void submit(Runnable task) {
        if (queue.isShutdown()) return;
        queue.execute(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("Erro na fila de impressão", e);
            }
        });
    }

    /** Encerramento: não aceita novos e espera a impressão em andamento terminar (até 30 s). */
    public void shutdown() {
        if (retryTimer != null) retryTimer.shutdownNow();
        queue.shutdown();
        try {
            if (!queue.awaitTermination(30, TimeUnit.SECONDS)) queue.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            queue.shutdownNow();
        }
    }
}
