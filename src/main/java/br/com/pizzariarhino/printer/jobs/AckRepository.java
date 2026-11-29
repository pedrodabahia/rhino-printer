package br.com.pizzariarhino.printer.jobs;

import br.com.pizzariarhino.printer.history.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Tabela {@code pending_acks}: confirmações de impressão que ainda não chegaram à API. */
public class AckRepository {

    private final Database db;

    public AckRepository(Database db) {
        this.db = db;
    }

    /** Coloca na fila (se já estiver, nada muda). */
    public void add(long jobId, Instant at) {
        db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT OR IGNORE INTO pending_acks (job_id, attempts, created_at) VALUES (?,0,?)")) {
                ps.setLong(1, jobId);
                ps.setLong(2, at.toEpochMilli());
                return ps.executeUpdate();
            }
        });
    }

    /** jobIds pendentes, do mais antigo para o mais novo. */
    public List<Long> pending() {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT job_id FROM pending_acks ORDER BY created_at, job_id");
                 ResultSet rs = ps.executeQuery()) {
                List<Long> out = new ArrayList<>();
                while (rs.next()) out.add(rs.getLong(1));
                return out;
            }
        });
    }

    /** Conta uma tentativa que falhou. */
    public void attemptFailed(long jobId, Instant at) {
        db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE pending_acks SET attempts=attempts+1, last_attempt_at=? WHERE job_id=?")) {
                ps.setLong(1, at.toEpochMilli());
                ps.setLong(2, jobId);
                return ps.executeUpdate();
            }
        });
    }

    /** A API respondeu 204/404: sai da fila. */
    public void remove(long jobId) {
        db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM pending_acks WHERE job_id=?")) {
                ps.setLong(1, jobId);
                return ps.executeUpdate();
            }
        });
    }

    public int size() {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM pending_acks"); ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }
}
