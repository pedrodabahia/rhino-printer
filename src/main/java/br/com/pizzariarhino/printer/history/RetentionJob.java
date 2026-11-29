package br.com.pizzariarhino.printer.history;

import br.com.pizzariarhino.printer.config.SettingsStore;
import br.com.pizzariarhino.printer.lgpd.AuditLog;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Retenção (LGPD): ao iniciar e a cada 6 horas,
 * anonimiza os registros mais velhos que o prazo da comanda completa e apaga os anonimizados há mais de 90 dias.
 */
public class RetentionJob {

    private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

    /** Quantos registros cada etapa afetou. */
    public record Result(int anonymized, int deleted) {
    }

    private final HistoryRepository repo;
    private final SettingsStore settings;
    private final AuditLog audit;
    private final StatusHub status;
    private final Clock clock;
    private ScheduledExecutorService scheduler;

    public RetentionJob(HistoryRepository repo, SettingsStore settings, AuditLog audit, StatusHub status, Clock clock) {
        this.repo = repo;
        this.settings = settings;
        this.audit = audit;
        this.status = status;
        this.clock = clock;
    }

    /** Roda agora e agenda a cada 6 h. */
    public void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("retention").factory());
        scheduler.scheduleAtFixedRate(this::safeRun, 0, 6, TimeUnit.HOURS);
    }

    public void stop() {
        if (scheduler != null) scheduler.shutdownNow();
    }

    private void safeRun() {
        try {
            runOnce();
        } catch (RuntimeException e) {
            log.error("Falha na retenção", e);
        }
    }

    /** Aplica a retenção uma vez. */
    public Result runOnce() {
        Instant now = clock.instant();
        int fullDays = Math.max(1, settings.get().fullRetentionDays);
        int anonDays = Math.max(1, settings.get().anonymizedRetentionDays);
        int anonymized = repo.anonymizeReceivedBefore(now.minus(Duration.ofDays(fullDays)), now);
        int deleted = repo.deleteAnonymizedBefore(now.minus(Duration.ofDays(anonDays)));
        if (anonymized > 0 || deleted > 0) {
            log.info("Retenção: {} anonimizados, {} apagados", anonymized, deleted);
            if (anonymized > 0) audit.record("RETENCAO_ANONIMIZAR", anonymized, "prazo " + fullDays + " dias");
            if (deleted > 0) audit.record("RETENCAO_APAGAR", deleted, "prazo " + anonDays + " dias");
            status.publishHistoryChanged();
        }
        return new Result(anonymized, deleted);
    }
}
