package br.com.pizzariarhino.printer.lgpd;

import br.com.pizzariarhino.printer.api.Json;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.history.HistoryRepository;
import br.com.pizzariarhino.printer.status.StatusHub;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

/**
 * Direitos do titular (LGPD, art. 18): localizar, exportar, anonimizar ou apagar os registros de um cliente,
 * e apagar todo o histórico local. Cada ação vai para o {@link AuditLog} (sem os dados).
 */
public class PrivacyService {

    private final HistoryRepository repo;
    private final AuditLog audit;
    private final StatusHub status;
    private final Clock clock;

    public PrivacyService(HistoryRepository repo, AuditLog audit, StatusHub status, Clock clock) {
        this.repo = repo;
        this.audit = audit;
        this.status = status;
        this.clock = clock;
    }

    /** Registros de um cliente por telefone ou nome. */
    public List<HistoryRecord> find(String query) {
        return repo.findByCustomer(query);
    }

    /** Grava em JSON os registros informados (para entregar ao titular). */
    public void export(List<HistoryRecord> records, Path file) throws IOException {
        ArrayNode arr = Json.mapper().createArrayNode();
        for (HistoryRecord r : records) {
            ObjectNode n = arr.addObject();
            n.put("pedido", r.orderId());
            n.put("trabalho", r.jobId());
            n.put("recebidoEm", String.valueOf(r.receivedAt()));
            n.put("impressoEm", r.printedAt() == null ? null : r.printedAt().toString());
            n.put("tipo", r.fulfillmentLabel());
            n.put("origem", r.sourceLabel());
            n.put("pagamento", r.paymentMethod());
            if (r.total() != null) n.put("total", r.total());
            n.put("loja", r.storeName());
            n.put("cliente", r.customerName());
            n.put("telefone", r.phone());
            n.put("bairro", r.neighborhood());
            n.put("rua", r.street());
            n.put("numero", r.number());
            n.put("complemento", r.complement());
            n.put("localRetirada", r.pickupLocation());
            n.put("observacoes", r.notes());
            n.put("comanda", r.ticket());
            n.put("anonimizado", r.anonymizedAt() != null);
        }
        ObjectNode root = Json.mapper().createObjectNode();
        root.put("geradoEm", clock.instant().toString());
        root.put("origem", "Rhino Printer - histórico local de impressão");
        root.set("registros", arr);
        Json.mapper().writerWithDefaultPrettyPrinter().writeValue(file.toFile(), root);
        audit.record("TITULAR_EXPORTAR", records.size(), "exportação JSON");
    }

    /** Anonimiza os registros do cliente (mantém número do pedido, data e total). */
    public int anonymize(List<HistoryRecord> records) {
        int n = repo.anonymize(records, clock.instant());
        audit.record("TITULAR_ANONIMIZAR", n, "pedido do titular");
        status.publishHistoryChanged();
        return n;
    }

    /** Apaga de vez os registros do cliente. */
    public int delete(List<HistoryRecord> records) {
        int n = repo.delete(records.stream().map(HistoryRecord::jobId).toList());
        audit.record("TITULAR_APAGAR", n, "pedido do titular");
        status.publishHistoryChanged();
        return n;
    }

    /** Apaga todo o histórico local. */
    public int deleteAll() {
        int n = repo.deleteAll();
        audit.record("APAGAR_TUDO", n, "histórico local inteiro");
        status.publishHistoryChanged();
        return n;
    }

    public List<AuditLog.Entry> auditTrail() {
        return audit.recent(50);
    }
}
