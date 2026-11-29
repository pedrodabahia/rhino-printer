package br.com.pizzariarhino.printer.ui.history;

import br.com.pizzariarhino.printer.history.HistoryFilter;
import br.com.pizzariarhino.printer.history.PrintStatus;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;

import java.util.function.Consumer;

/** Barra de busca do histórico: número do pedido, período e status. */
class HistoryFilterBar extends FlowPane {

    private static final String ALL = "Todos";

    private final TextField number = new TextField();
    private final DatePicker from = new DatePicker();
    private final DatePicker to = new DatePicker();
    private final ComboBox<Object> status = new ComboBox<>(FXCollections.observableArrayList(ALL, PrintStatus.PRINTED, PrintStatus.FAILED, PrintStatus.RECEIVED));

    HistoryFilterBar(Consumer<HistoryFilter> onSearch) {
        super(10, 10);
        getStyleClass().add("filter-bar");
        number.setPromptText("Nº do pedido");
        number.setPrefColumnCount(8);
        number.textProperty().addListener((o, a, b) -> {
            if (!b.matches("\\d*")) number.setText(b.replaceAll("\\D", ""));
        });
        from.setPromptText("de");
        to.setPromptText("até");
        from.setPrefWidth(130);
        to.setPrefWidth(130);
        status.setValue(ALL);
        Button search = new Button("Buscar");
        search.getStyleClass().add("primary");
        search.setDefaultButton(true);
        search.setOnAction(e -> onSearch.accept(filter()));
        Button clear = new Button("Limpar");
        clear.setOnAction(e -> {
            number.clear();
            from.setValue(null);
            to.setValue(null);
            status.setValue(ALL);
            onSearch.accept(filter());
        });
        number.setOnAction(e -> onSearch.accept(filter()));
        getChildren().addAll(new Label("Pedido"), number, new Label("Período"), from, to, new Label("Status"), status, search, clear);
    }

    HistoryFilter filter() {
        Long id = number.getText().isBlank() ? null : Long.parseLong(number.getText());
        PrintStatus st = status.getValue() instanceof PrintStatus p ? p : null;
        return new HistoryFilter(id, from.getValue(), to.getValue(), st, 500);
    }
}
