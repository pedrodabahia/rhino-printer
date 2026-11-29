package br.com.pizzariarhino.printer.history;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Banco SQLite local ({@code rhino-printer.db}). Uma conexão só, usada com {@code synchronized}:
 * o volume é pequeno (dezenas de pedidos por hora) e isso evita "database is locked".
 * As tabelas são criadas/atualizadas na abertura ({@code PRAGMA user_version}).
 */
public class Database implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(Database.class);
    private static final int SCHEMA_VERSION = 1;

    /** Trecho de código que usa a conexão. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection c) throws SQLException;
    }

    private final Connection connection;

    public Database(Path file) {
        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA busy_timeout=5000");
                st.execute("PRAGMA foreign_keys=ON");
            }
            migrate();
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível abrir o banco local", e);
        }
    }

    private void migrate() throws SQLException {
        int version;
        try (Statement st = connection.createStatement(); var rs = st.executeQuery("PRAGMA user_version")) {
            version = rs.next() ? rs.getInt(1) : 0;
        }
        if (version < 1) {
            transaction(c -> {
                try (Statement st = c.createStatement()) {
                    st.execute("""
                            CREATE TABLE IF NOT EXISTS print_history (
                              job_id          INTEGER PRIMARY KEY,
                              order_id        INTEGER NOT NULL,
                              reason          TEXT    NOT NULL,
                              requested_by    TEXT,
                              status          TEXT    NOT NULL,
                              fail_reason     TEXT,
                              attempts        INTEGER NOT NULL DEFAULT 0,
                              received_at     INTEGER NOT NULL,
                              printed_at      INTEGER,
                              confirmed_at    INTEGER,
                              fulfillment     TEXT,
                              source          TEXT,
                              payment_method  TEXT,
                              total           REAL,
                              store_name      TEXT,
                              customer_name   TEXT,
                              phone           TEXT,
                              neighborhood    TEXT,
                              street          TEXT,
                              number          TEXT,
                              complement      TEXT,
                              pickup_location TEXT,
                              notes           TEXT,
                              ticket          TEXT,
                              anonymized_at   INTEGER
                            )""");
                    st.execute("CREATE INDEX IF NOT EXISTS ix_history_received ON print_history(received_at)");
                    st.execute("CREATE INDEX IF NOT EXISTS ix_history_order ON print_history(order_id)");
                    st.execute("""
                            CREATE TABLE IF NOT EXISTS pending_acks (
                              job_id          INTEGER PRIMARY KEY,
                              attempts        INTEGER NOT NULL DEFAULT 0,
                              created_at      INTEGER NOT NULL,
                              last_attempt_at INTEGER
                            )""");
                    st.execute("""
                            CREATE TABLE IF NOT EXISTS audit_log (
                              id       INTEGER PRIMARY KEY AUTOINCREMENT,
                              at       INTEGER NOT NULL,
                              action   TEXT    NOT NULL,
                              affected INTEGER NOT NULL,
                              detail   TEXT
                            )""");
                    st.execute("PRAGMA user_version=" + SCHEMA_VERSION);
                }
                return null;
            });
            log.info("Banco local criado (versão {})", SCHEMA_VERSION);
        }
    }

    /** Executa com a conexão (sem transação explícita). */
    public synchronized <T> T with(SqlWork<T> work) {
        try {
            return work.run(connection);
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    /** Executa tudo numa transação: ou grava tudo, ou nada. */
    public synchronized <T> T transaction(SqlWork<T> work) {
        try {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            log.warn("Erro ao fechar o banco", e);
        }
    }

    /** Erro de banco (não verificado). */
    public static class DataAccessException extends RuntimeException {
        public DataAccessException(SQLException cause) {
            super("Erro no banco local: " + cause.getMessage(), cause);
        }
    }
}
