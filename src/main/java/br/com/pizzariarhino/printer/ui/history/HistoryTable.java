package br.com.pizzariarhino.printer.ui.history;

import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.history.PrintStatus;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;

import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** Tabela do histórico: data/hora, pedido, tipo, origem, motivo, status e total. Duplo clique abre a comanda. */
class HistoryTable extends TableView<HistoryRecord> {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());
    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"));

    HistoryTable(Consumer<HistoryRecord> onOpen) {
        setPlaceholder(new javafx.scene.control.Label("Nenhum pedido encontrado"));
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        setPrefHeight(480);
        getColumns().add(col("Data/hora", 140, r -> WHEN.format(r.receivedAt())));
        getColumns().add(col("Pedido", 80, r -> "#" + r.orderId()));
        getColumns().add(col("Tipo", 90, HistoryRecord::fulfillmentLabel));
        getColumns().add(col("Origem", 80, HistoryRecord::sourceLabel));
        getColumns().add(col("Motivo", 110, HistoryRecord::reasonLabel));
        TableColumn<HistoryRecord, String> status = col("Status", 100, r -> r.status().toString());
        status.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("text-error", "text-ok");
                setText(empty ? null : item);
                if (!empty && getTableRow() != null && getTableRow().getItem() != null) {
                    getStyleClass().add(getTableRow().getItem().status() == PrintStatus.FAILED ? "text-error"
                            : getTableRow().getItem().status() == PrintStatus.PRINTED ? "text-ok" : "hint");
                }
            }
        });
        getColumns().add(status);
        getColumns().add(col("Total", 100, r -> r.total() == null ? "-" : BRL.format(r.total())));
        setRowFactory(t -> {
            TableRow<HistoryRecord> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) onOpen.accept(row.getItem());
            });
            return row;
        });
    }

    private static TableColumn<HistoryRecord, String> col(String name, double width, Function<HistoryRecord, String> value) {
        TableColumn<HistoryRecord, String> c = new TableColumn<>(name);
        c.setPrefWidth(width);
        c.setCellValueFactory(cd -> new SimpleStringProperty(value.apply(cd.getValue())));
        return c;
    }
}
