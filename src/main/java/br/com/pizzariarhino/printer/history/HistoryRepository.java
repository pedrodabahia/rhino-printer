package br.com.pizzariarhino.printer.history;

import br.com.pizzariarhino.printer.lgpd.Anonymizer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acesso à tabela {@code print_history} do SQLite.
 * Datas em milissegundos desde 1970 (UTC).
 */
public class HistoryRepository {

    private static final String COLUMNS = """
            job_id, order_id, reason, requested_by, status, fail_reason, attempts, received_at, printed_at, confirmed_at,
            fulfillment, source, payment_method, total, store_name, customer_name, phone, neighborhood, street, number,
            complement, pickup_location, notes, ticket, anonymized_at""";

    private final Database db;
    private final ZoneId zone;

    public HistoryRepository(Database db) {
        this(db, ZoneId.systemDefault());
    }

    public HistoryRepository(Database db, ZoneId zone) {
        this.db = db;
        this.zone = zone;
    }

    /** Grava um trabalho recém-chegado. Se o jobId já existir, não mexe e devolve {@code false}. */
    public boolean insertIfAbsent(HistoryRecord r) {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR IGNORE INTO print_history (" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
                int i = 1;
                ps.setLong(i++, r.jobId());
                ps.setLong(i++, r.orderId());
                ps.setString(i++, r.reason());
                ps.setString(i++, r.requestedBy());
                ps.setString(i++, r.status().name());
                ps.setString(i++, r.failReason());
                ps.setInt(i++, r.attempts());
                setInstant(ps, i++, r.receivedAt());
                setInstant(ps, i++, r.printedAt());
                setInstant(ps, i++, r.confirmedAt());
                ps.setString(i++, r.fulfillment());
                ps.setString(i++, r.source());
                ps.setString(i++, r.paymentMethod());
                if (r.total() == null) ps.setNull(i++, Types.REAL);
                else ps.setDouble(i++, r.total());
                ps.setString(i++, r.storeName());
                ps.setString(i++, r.customerName());
                ps.setString(i++, r.phone());
                ps.setString(i++, r.neighborhood());
                ps.setString(i++, r.street());
                ps.setString(i++, r.number());
                ps.setString(i++, r.complement());
                ps.setString(i++, r.pickupLocation());
                ps.setString(i++, r.notes());
                ps.setString(i++, r.ticket());
                setInstant(ps, i, r.anonymizedAt());
                return ps.executeUpdate() > 0;
            }
        });
    }

    public Optional<HistoryRecord> find(long jobId) {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM print_history WHERE job_id = ?")) {
                ps.setLong(1, jobId);
                List<HistoryRecord> list = readAll(ps);
                return list.isEmpty() ? Optional.empty() : Optional.of(list.getFirst());
            }
        });
    }

    /**
     * Marca como impresso E coloca a confirmação na fila {@code pending_acks}, na mesma transação:
     * se o computador desligar logo depois, a confirmação não se perde e o pedido não sai duas vezes.
     */
    public void markPrintedAndQueueAck(long jobId, Instant at) {
        db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE print_history SET status='PRINTED', printed_at=?, fail_reason=NULL, attempts=attempts+1 WHERE job_id=?")) {
                ps.setLong(1, at.toEpochMilli());
                ps.setLong(2, jobId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR IGNORE INTO pending_acks (job_id, attempts, created_at) VALUES (?, 0, ?)")) {
                ps.setLong(1, jobId);
                ps.setLong(2, at.toEpochMilli());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Impressão deu errado: guarda o motivo (sem dados pessoais). */
    public void markFailed(long jobId, String reason) {
        update("UPDATE print_history SET status='FAILED', fail_reason=?, attempts=attempts+1 WHERE job_id=?", reason, jobId);
    }

    /** A API confirmou ({@code 204}) ou não conhece mais o trabalho ({@code 404}). */
    public void markConfirmed(long jobId, Instant at) {
        update("UPDATE print_history SET confirmed_at=? WHERE job_id=? AND confirmed_at IS NULL", at.toEpochMilli(), jobId);
    }

    /** Lista para a tela de histórico, mais recentes primeiro. */
    public List<HistoryRecord> search(HistoryFilter f) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM print_history WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (f.orderId() != null) {
            sql.append(" AND order_id = ?");
            args.add(f.orderId());
        }
        if (f.from() != null) {
            sql.append(" AND received_at >= ?");
            args.add(f.from().atStartOfDay(zone).toInstant().toEpochMilli());
        }
        if (f.to() != null) {
            sql.append(" AND received_at < ?");
            args.add(f.to().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
        }
        if (f.status() != null) {
            sql.append(" AND status = ?");
            args.add(f.status().name());
        }
        sql.append(" ORDER BY received_at DESC, job_id DESC LIMIT ?");
        args.add(f.limit() <= 0 ? 500 : f.limit());
        return query(sql.toString(), args.toArray());
    }

    /** Recebidos ou com falha desde {@code since}, que ainda têm a comanda: em ordem de chegada. */
    public List<HistoryRecord> pending(Instant since) {
        return query("SELECT " + COLUMNS + " FROM print_history WHERE status IN ('RECEIVED','FAILED') AND received_at >= ?"
                + " AND ticket IS NOT NULL ORDER BY received_at ASC, job_id ASC", since.toEpochMilli());
    }

    /** Quantos foram impressos desde {@code since}. */
    public int countPrintedSince(Instant since) {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM print_history WHERE status='PRINTED' AND printed_at >= ?")) {
                ps.setLong(1, since.toEpochMilli());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        });
    }

    /** O último impresso. */
    public Optional<HistoryRecord> lastPrinted() {
        List<HistoryRecord> list = query("SELECT " + COLUMNS + " FROM print_history WHERE status='PRINTED' ORDER BY printed_at DESC LIMIT 1");
        return list.isEmpty() ? Optional.empty() : Optional.of(list.getFirst());
    }

    /** Busca para os direitos do titular: telefone (só dígitos, contém) ou nome (contém, sem diferenciar maiúsculas). */
    public List<HistoryRecord> findByCustomer(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return List.of();
        String digits = q.replaceAll("\\D", "");
        if (digits.length() >= 4 && digits.length() == q.replaceAll("[\\s()+.-]", "").length()) {
            return query("SELECT " + COLUMNS + " FROM print_history WHERE phone LIKE ? ORDER BY received_at DESC", "%" + digits + "%");
        }
        return query("SELECT " + COLUMNS + " FROM print_history WHERE customer_name LIKE ? COLLATE NOCASE ORDER BY received_at DESC",
                "%" + q + "%");
    }

    /** Anonimiza os não-anonimizados que chegaram antes de {@code before}. Devolve quantos. */
    public int anonymizeReceivedBefore(Instant before, Instant now) {
        List<HistoryRecord> rows = query("SELECT " + COLUMNS + " FROM print_history WHERE anonymized_at IS NULL AND received_at < ?",
                before.toEpochMilli());
        return anonymize(rows, now);
    }

    /** Anonimiza registros específicos (pedido do titular). */
    public int anonymize(List<HistoryRecord> rows, Instant now) {
        if (rows.isEmpty()) return 0;
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    UPDATE print_history SET customer_name=?, phone=?, neighborhood=NULL, street=NULL, number=NULL,
                      complement=NULL, pickup_location=NULL, notes=NULL, requested_by=NULL, ticket=NULL, anonymized_at=?
                    WHERE job_id=?""")) {
                for (HistoryRecord r : rows) {
                    ps.setString(1, Anonymizer.initials(r.customerName()));
                    ps.setString(2, Anonymizer.lastDigits(r.phone()));
                    ps.setLong(3, r.anonymizedAt() != null ? r.anonymizedAt().toEpochMilli() : now.toEpochMilli());
                    ps.setLong(4, r.jobId());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return rows.size();
        });
    }

    /** Apaga os anonimizados antes de {@code before}. */
    public int deleteAnonymizedBefore(Instant before) {
        return update("DELETE FROM print_history WHERE anonymized_at IS NOT NULL AND anonymized_at < ?", before.toEpochMilli());
    }

    /** Apaga registros específicos. */
    public int delete(List<Long> jobIds) {
        if (jobIds.isEmpty()) return 0;
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM print_history WHERE job_id=?")) {
                for (long id : jobIds) {
                    ps.setLong(1, id);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return jobIds.size();
        });
    }

    /** Apaga todo o histórico local. */
    public int deleteAll() {
        return update("DELETE FROM print_history");
    }

    private int update(String sql, Object... args) {
        return db.with(c -> {
            try (PreparedStatement ps = prepare(c, sql, args)) {
                return ps.executeUpdate();
            }
        });
    }

    private List<HistoryRecord> query(String sql, Object... args) {
        return db.with(c -> {
            try (PreparedStatement ps = prepare(c, sql, args)) {
                return readAll(ps);
            }
        });
    }

    private static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
        return ps;
    }

    private static List<HistoryRecord> readAll(PreparedStatement ps) throws SQLException {
        List<HistoryRecord> out = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(map(rs));
        }
        return out;
    }

    private static HistoryRecord map(ResultSet rs) throws SQLException {
        double total = rs.getDouble("total");
        Double totalOrNull = rs.wasNull() ? null : total;
        return new HistoryRecord(
                rs.getLong("job_id"), rs.getLong("order_id"), rs.getString("reason"), rs.getString("requested_by"),
                PrintStatus.valueOf(rs.getString("status")), rs.getString("fail_reason"), rs.getInt("attempts"),
                instant(rs, "received_at"), instant(rs, "printed_at"), instant(rs, "confirmed_at"),
                rs.getString("fulfillment"), rs.getString("source"), rs.getString("payment_method"), totalOrNull,
                rs.getString("store_name"), rs.getString("customer_name"), rs.getString("phone"), rs.getString("neighborhood"),
                rs.getString("street"), rs.getString("number"), rs.getString("complement"), rs.getString("pickup_location"),
                rs.getString("notes"), rs.getString("ticket"), instant(rs, "anonymized_at"));
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : Instant.ofEpochMilli(v);
    }

    private static void setInstant(PreparedStatement ps, int i, Instant v) throws SQLException {
        if (v == null) ps.setNull(i, Types.INTEGER);
        else ps.setLong(i, v.toEpochMilli());
    }
}
