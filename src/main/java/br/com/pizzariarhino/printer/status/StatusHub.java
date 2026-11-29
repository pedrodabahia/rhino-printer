package br.com.pizzariarhino.printer.status;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Ponto central de status: os serviços publicam aqui e as telas/bandeja escutam.
 * Os ouvintes são chamados na thread de quem publicou; a interface deve repassar para a thread do JavaFX.
 */
public class StatusHub {

    /** Recebe avisos de mudança. Todos os métodos têm implementação vazia. */
    public interface Listener {
        default void connectionChanged(ConnectionStatus status) {
        }

        default void printerChanged(PrinterHealth health) {
        }

        /** O histórico mudou (trabalho recebido, impresso, falhou, apagado…). */
        default void historyChanged() {
        }

        default void pausedChanged(boolean paused) {
        }

        /** Algo que merece notificação na bandeja (ex.: falha de impressão). */
        default void alert(String title, String message) {
        }
    }

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private volatile ConnectionStatus connection = ConnectionStatus.of(ConnectionState.NO_KEY);
    private volatile PrinterHealth printer = PrinterHealth.ready();

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public ConnectionStatus connection() {
        return connection;
    }

    public PrinterHealth printer() {
        return printer;
    }

    public void publishConnection(ConnectionStatus status) {
        connection = status;
        listeners.forEach(l -> l.connectionChanged(status));
    }

    public void publishPrinter(PrinterHealth health) {
        boolean changed = !health.equals(printer);
        printer = health;
        if (changed) listeners.forEach(l -> l.printerChanged(health));
    }

    public void publishHistoryChanged() {
        listeners.forEach(Listener::historyChanged);
    }

    public void publishPaused(boolean paused) {
        listeners.forEach(l -> l.pausedChanged(paused));
    }

    public void publishAlert(String title, String message) {
        listeners.forEach(l -> l.alert(title, message));
    }
}
