package br.com.pizzariarhino.printer.ui.history;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.history.HistoryFilter;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.status.StatusHub;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.View;
import br.com.pizzariarhino.printer.ui.history.modal.TicketDialog;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Histórico local (SQLite): busca, lista, ver comanda e reimprimir. */
public class HistoryView implements View, StatusHub.Listener {

    private final AppContext ctx;
    private final HistoryFilterBar filterBar;
    private final HistoryTable table;
    private final VBox root = new VBox(12);
    private HistoryFilter lastFilter = HistoryFilter.all();
    private boolean visible;

    public HistoryView(AppContext ctx) {
        this.ctx = ctx;
        this.filterBar = new HistoryFilterBar(this::search);
        this.table = new HistoryTable(this::openTicket);

        Button open = new Button("Ver comanda");
        open.setOnAction(e -> selected(this::openTicket));
        Button reprint = new Button("Reimprimir");
        reprint.getStyleClass().add("primary");
        reprint.setOnAction(e -> selected(this::reprint));
        open.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        reprint.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        root.getChildren().addAll(filterBar, table, new HBox(10, open, reprint));
        ctx.status().addListener(this);
    }

    @Override
    public String title() {
        return "Histórico de pedidos";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        visible = true;
        search(filterBar.filter());
    }

    private void search(HistoryFilter f) {
        lastFilter = f;
        Fx.background(() -> ctx.history().search(f), list -> table.setItems(FXCollections.observableArrayList(list)),
                err -> Dialogs.error("Histórico", err.getMessage()));
    }

    private void selected(java.util.function.Consumer<HistoryRecord> action) {
        HistoryRecord r = table.getSelectionModel().getSelectedItem();
        if (r != null) action.accept(r);
    }

    private void openTicket(HistoryRecord r) {
        new TicketDialog(r, () -> reprint(r)).show();
    }

    /** Reimpressão local (comanda guardada, sem API). */
    private void reprint(HistoryRecord r) {
        ctx.jobs().reprintLocal(r).whenComplete((ok, err) -> Fx.later(() -> {
            if (err == null) Dialogs.info("Reimprimir", "Pedido #" + r.orderId() + " enviado para a impressora.");
            else Dialogs.error("Reimprimir", rootMessage(err));
        }));
    }

    private static String rootMessage(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c instanceof java.util.concurrent.CompletionException) c = c.getCause();
        return c.getMessage();
    }

    @Override
    public void historyChanged() {
        if (visible && root.getScene() != null) Fx.later(() -> search(lastFilter));
    }
}
