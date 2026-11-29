package br.com.pizzariarhino.printer.ui.dashboard;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.history.PrintStatus;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Forms;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Cartão com os trabalhos pendentes ou que falharam, e o botão "Tentar de novo". */
class PendingList extends Card {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private final VBox rows = new VBox(6);
    private final Button retry = new Button("Tentar de novo");

    PendingList(AppContext ctx) {
        super("Fila: pendentes e com falha");
        retry.getStyleClass().add("primary");
        retry.setOnAction(e -> ctx.jobs().retryPending());
        getChildren().addAll(rows, retry);
    }

    void update(List<HistoryRecord> pending, boolean paused) {
        rows.getChildren().clear();
        if (pending.isEmpty()) {
            rows.getChildren().add(Forms.hint("Nada pendente. Tudo impresso."));
        }
        for (HistoryRecord r : pending) {
            Label order = new Label("Pedido #" + r.orderId() + (r.isReprint() ? " (reimpressão)" : ""));
            order.getStyleClass().add("bold");
            Label when = new Label(TIME.format(r.receivedAt()));
            String why = r.status() == PrintStatus.FAILED ? "Falhou: " + r.failReason()
                    : paused ? "Aguardando (impressão pausada)" : "Aguardando impressão";
            Label reason = new Label(why);
            reason.getStyleClass().add(r.status() == PrintStatus.FAILED ? "text-error" : "hint");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(10, when, order, spacer, reason);
            row.getStyleClass().add("list-row");
            rows.getChildren().add(row);
        }
        retry.setVisible(!pending.isEmpty());
        retry.setManaged(!pending.isEmpty());
        getStyleClass().remove("card-alert");
        if (pending.stream().anyMatch(r -> r.status() == PrintStatus.FAILED)) getStyleClass().add("card-alert");
    }
}
