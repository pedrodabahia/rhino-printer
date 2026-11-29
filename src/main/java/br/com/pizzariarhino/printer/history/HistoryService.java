package br.com.pizzariarhino.printer.history;

import br.com.pizzariarhino.printer.api.dto.OrderDto;
import br.com.pizzariarhino.printer.api.dto.PrintPayload;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Regras do histórico usadas pelas telas e pelo processador: converter o trabalho recebido em registro,
 * números do painel (impressos hoje, último impresso) e buscas.
 */
public class HistoryService {

    private final HistoryRepository repo;
    private final Clock clock;

    public HistoryService(HistoryRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    public HistoryRepository repository() {
        return repo;
    }

    /** Registro inicial ({@link PrintStatus#RECEIVED}) a partir do que veio da API. */
    public HistoryRecord fromPayload(PrintPayload p) {
        OrderDto o = p.order();
        Instant now = clock.instant();
        if (o == null) {
            return new HistoryRecord(p.jobId(), 0, p.reason(), p.requestedBy(), PrintStatus.RECEIVED, null, 0, now,
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, p.ticket(), null);
        }
        return new HistoryRecord(p.jobId(), o.id(), p.reason(), p.requestedBy(), PrintStatus.RECEIVED, null, 0, now,
                null, null, o.fulfillment(), o.source(), o.paymentMethod(), o.total() == null ? null : o.total().doubleValue(),
                o.storeName(), o.customerName(), o.phone(), o.neighborhood(), o.street(), o.number(), o.complement(),
                o.pickupLocation(), o.notes(), p.ticket(), null);
    }

    public Optional<HistoryRecord> find(long jobId) {
        return repo.find(jobId);
    }

    public List<HistoryRecord> search(HistoryFilter filter) {
        return repo.search(filter);
    }

    /** Pedidos impressos desde a meia-noite (fuso do computador). */
    public int printedToday() {
        Instant midnight = LocalDate.now(clock.withZone(java.time.ZoneId.systemDefault()))
                .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        return repo.countPrintedSince(midnight);
    }

    public Optional<HistoryRecord> lastPrinted() {
        return repo.lastPrinted();
    }

    /** Pendentes ou com falha das últimas 12 h (a mesma janela em que a API reenvia). */
    public List<HistoryRecord> pending() {
        return repo.pending(clock.instant().minus(java.time.Duration.ofHours(12)));
    }
}
