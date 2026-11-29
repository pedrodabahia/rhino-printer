package br.com.pizzariarhino.printer.ui.dashboard;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.status.ConnectionState;
import br.com.pizzariarhino.printer.status.ConnectionStatus;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.StatusPill;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

import java.time.Duration;
import java.time.Instant;

/** Cartão "Conexão": estado, loja, impressora e botão Reconectar. */
class ConnectionCard extends Card {

    private final StatusPill pill = new StatusPill();
    private final Label store = new Label();
    private final Label detail = new Label();

    ConnectionCard(AppContext ctx) {
        super("Conexão");
        Button reconnect = new Button("Reconectar agora");
        reconnect.setOnAction(e -> ctx.reconnectNow());
        store.getStyleClass().add("big-text");
        detail.getStyleClass().add("hint");
        getChildren().addAll(pill, store, detail, new HBox(8, reconnect));
    }

    void update(ConnectionStatus s) {
        StatusPill.Tone tone = switch (s.state()) {
            case CONNECTED -> StatusPill.Tone.OK;
            case CONNECTING, RECONNECTING -> StatusPill.Tone.WARN;
            case INVALID_KEY, NO_KEY -> StatusPill.Tone.ERROR;
            case STOPPED -> StatusPill.Tone.NEUTRAL;
        };
        pill.set(tone, s.state().label());
        store.setText(s.storeName() == null ? "Loja: —" : "Loja " + s.storeName());
        String printer = s.printerName() == null ? "" : "Impressora: " + s.printerName();
        if (s.state() == ConnectionState.RECONNECTING && s.nextRetryAt() != null) {
            long secs = Math.max(0, Duration.between(Instant.now(), s.nextRetryAt()).toSeconds());
            printer += (printer.isEmpty() ? "" : " · ") + "nova tentativa em " + secs + " s";
        }
        if (s.state() == ConnectionState.INVALID_KEY || s.state() == ConnectionState.NO_KEY) {
            printer = "Informe uma chave válida na tela Conexão.";
        }
        detail.setText(printer);
    }
}
