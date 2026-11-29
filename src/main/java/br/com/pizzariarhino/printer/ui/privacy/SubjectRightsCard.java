package br.com.pizzariarhino.printer.ui.privacy;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.Fx;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/** Direitos do titular: buscar por telefone ou nome, exportar em JSON, anonimizar ou apagar. */
class SubjectRightsCard extends Card {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext ctx;
    private final TextField query = new TextField();
    private final TableView<HistoryRecord> table = new TableView<>();
    private final Runnable afterChange;

    SubjectRightsCard(AppContext ctx, Runnable afterChange) {
        super("Direitos do titular");
        this.ctx = ctx;
        this.afterChange = afterChange;
        query.setPromptText("Telefone ou nome do cliente");
        HBox.setHgrow(query, Priority.ALWAYS);
        Button search = new Button("Buscar");
        search.setOnAction(e -> search());
        query.setOnAction(e -> search());

        table.setPlaceholder(new javafx.scene.control.Label("Busque pelo telefone ou nome"));
        table.setPrefHeight(220);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getColumns().add(col("Data", r -> WHEN.format(r.receivedAt())));
        table.getColumns().add(col("Pedido", r -> "#" + r.orderId()));
        table.getColumns().add(col("Cliente", r -> nz(r.customerName())));
        table.getColumns().add(col("Telefone", r -> nz(r.phone())));
        table.getColumns().add(col("Situação", r -> r.anonymizedAt() != null ? "anonimizado" : "completo"));

        Button export = new Button("Exportar JSON");
        export.setOnAction(e -> export());
        Button anonymize = new Button("Anonimizar");
        anonymize.setOnAction(e -> anonymize());
        Button delete = new Button("Apagar");
        delete.getStyleClass().add("danger");
        delete.setOnAction(e -> delete());

        getChildren().addAll(Forms.hint("Use quando um cliente pedir acesso, correção ou exclusão dos dados dele. "
                        + "As ações valem para todos os registros listados e ficam registradas no log de auditoria."),
                new HBox(8, query, search), table, new HBox(8, export, anonymize, delete));
    }

    private static TableColumn<HistoryRecord, String> col(String name, Function<HistoryRecord, String> f) {
        TableColumn<HistoryRecord, String> c = new TableColumn<>(name);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }

    private static String nz(String s) {
        return s == null ? "-" : s;
    }

    private void search() {
        String q = query.getText();
        Fx.background(() -> ctx.privacy().find(q), list -> table.setItems(FXCollections.observableArrayList(list)),
                err -> Dialogs.error("Busca", err.getMessage()));
    }

    private List<HistoryRecord> found() {
        List<HistoryRecord> list = List.copyOf(table.getItems());
        if (list.isEmpty()) Dialogs.info("Direitos do titular", "Busque o cliente primeiro.");
        return list;
    }

    private void export() {
        List<HistoryRecord> list = found();
        if (list.isEmpty()) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Exportar dados do cliente");
        fc.setInitialFileName("dados-cliente.json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File f = fc.showSaveDialog(table.getScene().getWindow());
        if (f == null) return;
        Fx.background(() -> {
            ctx.privacy().export(list, f.toPath());
            return null;
        }, ok -> Dialogs.info("Exportar", list.size() + " registro(s) exportado(s)."), err -> Dialogs.error("Exportar", err.getMessage()));
    }

    private void anonymize() {
        List<HistoryRecord> list = found();
        if (list.isEmpty() || !Dialogs.confirm("Anonimizar", "Anonimizar " + list.size() + " registro(s) deste cliente? "
                + "A comanda guardada será descartada.")) return;
        Fx.background(() -> ctx.privacy().anonymize(list), n -> {
            Dialogs.info("Anonimizar", n + " registro(s) anonimizado(s).");
            table.getItems().clear();
            afterChange.run();
        }, err -> Dialogs.error("Anonimizar", err.getMessage()));
    }

    private void delete() {
        List<HistoryRecord> list = found();
        if (list.isEmpty() || !Dialogs.confirm("Apagar", "Apagar de vez " + list.size() + " registro(s) deste cliente?")) return;
        Fx.background(() -> ctx.privacy().delete(list), n -> {
            Dialogs.info("Apagar", n + " registro(s) apagado(s).");
            table.getItems().clear();
            afterChange.run();
        }, err -> Dialogs.error("Apagar", err.getMessage()));
    }
}
