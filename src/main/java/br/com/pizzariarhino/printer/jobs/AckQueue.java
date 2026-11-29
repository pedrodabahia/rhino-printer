package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.api.AckResult;
import br.com.pizzariarhino.printer.api.ApiException;
import br.com.pizzariarhino.printer.history.HistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Fila persistente de confirmações ({@code POST /printer/jobs/{id}/printed}).
 * O trabalho entra na fila na mesma transação em que é marcado como impresso;
 * daqui sai só quando a API responde 204 ou 404. Reenvia a cada 15 s e logo que o stream reconecta.
 * Roda numa thread própria para uma API lenta não atrasar a próxima comanda.
 */
public class AckQueue {

    private static final Logger log = LoggerFactory.getLogger(AckQueue.class);

    private final AckRepository repo;
    private final HistoryRepository history;
    private final AckSender sender;
    private final Clock clock;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("ack-queue").factory());
    private ScheduledExecutorService timer;

    public AckQueue(AckRepository repo, HistoryRepository history, AckSender sender, Clock clock) {
        this.repo = repo;
        this.history = history;
        this.sender = sender;
        this.clock = clock;
    }

    /** Liga o reenvio periódico. */
    public void start() {
        timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("ack-timer").factory());
        timer.scheduleWithFixedDelay(this::flushAsync, 2, 15, TimeUnit.SECONDS);
    }

    /** Põe na fila (se ainda não estiver) e tenta enviar logo. */
    public void enqueue(long jobId) {
        repo.add(jobId, clock.instant());
        flushAsync();
    }

    /** Pede um envio da fila em segundo plano. */
    public void flushAsync() {
        if (!worker.isShutdown()) worker.execute(this::flush);
    }

    /**
     * Envia tudo que está na fila, em ordem. Para na primeira falha de rede (tenta de novo depois).
     *
     * @return quantas confirmações saíram da fila
     */
    public int flush() {
        int done = 0;
        for (long jobId : repo.pending()) {
            try {
                AckResult r = sender.confirmPrinted(jobId);
                Instant now = clock.instant();
                repo.remove(jobId);
                history.markConfirmed(jobId, now);
                done++;
                if (r == AckResult.NOT_FOUND) log.info("Confirmação jobId={}: 404 (trabalho não existe mais)", jobId);
                else log.info("Confirmado jobId={}", jobId);
            } catch (ApiException e) {
                repo.attemptFailed(jobId, clock.instant());
                log.info("Confirmação jobId={} ficou na fila: {}", jobId, e.getMessage());
                break;
            } catch (RuntimeException e) {
                log.error("Erro inesperado ao confirmar jobId={}", jobId, e);
                break;
            }
        }
        return done;
    }

    public int size() {
        return repo.size();
    }

    /** Encerramento: para o timer e tenta uma última vez (rápido); o que sobrar fica gravado no banco. */
    public void shutdown() {
        if (timer != null) timer.shutdownNow();
        worker.shutdown();
        try {
            worker.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        worker.shutdownNow();
    }
}
