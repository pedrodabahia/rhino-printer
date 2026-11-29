package br.com.pizzariarhino.printer.ui.dashboard;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.status.ConnectionStatus;
import br.com.pizzariarhino.printer.status.PrinterHealth;
import br.com.pizzariarhino.printer.status.StatusHub;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.View;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Painel inicial: conexão, impressora, números do dia, último pedido e fila de pendentes. */
public class DashboardView implements View, StatusHub.Listener {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext ctx;
    private final ConnectionCard connection;
    private final PrinterCard printer;
    private final PendingList pending;
    private final Label today = new Label("0");
    private final Label last = new Label("—");
    private final VBox root = new VBox(16);

    public DashboardView(AppContext ctx) {
        this.ctx = ctx;
        this.connection = new ConnectionCard(ctx);
        this.printer = new PrinterCard(ctx);
        this.pending = new PendingList(ctx);
        today.getStyleClass().add("huge-number");
        last.getStyleClass().add("big-text");
        last.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(16);
        grid.add(connection, 0, 0);
        grid.add(printer, 1, 0);
        grid.add(new Card("Impressos hoje", today), 0, 1);
        grid.add(new Card("Último pedido impresso", last), 1, 1);
        var col = new javafx.scene.layout.ColumnConstraints();
        col.setPercentWidth(50);
        grid.getColumnConstraints().addAll(col, col);
        root.getChildren().addAll(grid, pending);

        ctx.status().addListener(this);
        // atualiza a contagem regressiva de "nova tentativa em N s"
        Timeline tick = new Timeline(new KeyFrame(Duration.seconds(1), e -> connection.update(ctx.status().connection())));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
    }

    @Override
    public String title() {
        return "Painel";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        connection.update(ctx.status().connection());
        printer.update(ctx.status().printer(), ctx.jobs().isPaused());
        reloadHistory();
    }

    private void reloadHistory() {
        record Snapshot(int today, Optional<HistoryRecord> last, List<HistoryRecord> pending) {
        }
        Fx.background(() -> new Snapshot(ctx.history().printedToday(), ctx.history().lastPrinted(), ctx.history().pending()),
                s -> {
                    today.setText(String.valueOf(s.today()));
                    last.setText(s.last().map(r -> "Pedido #" + r.orderId() + " · " + r.fulfillmentLabel() + " · "
                            + WHEN.format(r.printedAt())).orElse("—"));
                    pending.update(s.pending(), ctx.jobs().isPaused());
                }, err -> {
                });
    }

    @Override
    public void connectionChanged(ConnectionStatus s) {
        Fx.later(() -> connection.update(s));
    }

    @Override
    public void printerChanged(PrinterHealth h) {
        Fx.later(() -> printer.update(h, ctx.jobs().isPaused()));
    }

    @Override
    public void pausedChanged(boolean paused) {
        Fx.later(() -> {
            printer.update(ctx.status().printer(), paused);
            reloadHistory();
        });
    }

    @Override
    public void historyChanged() {
        Fx.later(this::reloadHistory);
    }
}
