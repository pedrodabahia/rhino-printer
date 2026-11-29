package br.com.pizzariarhino.printer.lgpd;

import br.com.pizzariarhino.printer.history.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Log de auditoria local das ações de privacidade (exportar, anonimizar, apagar, retenção).
 * Guarda só o tipo da ação, quantos registros e um detalhe técnico — nunca os dados apagados.
 */
public class AuditLog {

    /** Uma linha do log de auditoria. */
    public record Entry(Instant at, String action, int affected, String detail) {
    }

    private final Database db;
    private final Clock clock;

    public AuditLog(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    /** Registra uma ação. {@code detail} não pode conter dados pessoais. */
    public void record(String action, int affected, String detail) {
        db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO audit_log (at, action, affected, detail) VALUES (?,?,?,?)")) {
                ps.setLong(1, clock.instant().toEpochMilli());
                ps.setString(2, action);
                ps.setInt(3, affected);
                ps.setString(4, detail);
                return ps.executeUpdate();
            }
        });
    }

    /** As últimas ações, mais recentes primeiro. */
    public List<Entry> recent(int limit) {
        return db.with(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT at, action, affected, detail FROM audit_log ORDER BY id DESC LIMIT ?")) {
                ps.setInt(1, limit);
                List<Entry> out = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new Entry(Instant.ofEpochMilli(rs.getLong(1)), rs.getString(2), rs.getInt(3), rs.getString(4)));
                    }
                }
                return out;
            }
        });
    }
}
