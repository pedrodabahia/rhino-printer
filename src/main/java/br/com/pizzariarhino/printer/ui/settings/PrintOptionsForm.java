package br.com.pizzariarhino.printer.ui.settings;

import br.com.pizzariarhino.printer.config.CutMode;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Forms;
import javafx.collections.FXCollections;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Vias, avanço, corte, destaque do número, impressão automática, gaveta e bipe. */
class PrintOptionsForm extends VBox {

    private final Spinner<Integer> copies = new Spinner<>(1, 3, 1);
    private final Spinner<Integer> feed = new Spinner<>(0, 15, 4);
    private final ComboBox<CutMode> cut = new ComboBox<>(FXCollections.observableArrayList(CutMode.values()));
    private final CheckBox highlight = new CheckBox("Destacar \"PEDIDO #N\" (negrito, tamanho duplo)");
    private final CheckBox autoPrint = new CheckBox("Imprimir automaticamente os pedidos aceitos");
    private final CheckBox drawer = new CheckBox("Abrir a gaveta de dinheiro a cada comanda");
    private final CheckBox beep = new CheckBox("Bipe ao imprimir");

    PrintOptionsForm() {
        super(10);
        copies.setPrefWidth(90);
        feed.setPrefWidth(90);
        GridPane g = Forms.grid();
        Forms.row(g, "Número de vias", copies);
        Forms.row(g, "Linhas de avanço", feed);
        Forms.row(g, "Corte do papel", cut);
        getChildren().addAll(g, highlight, autoPrint, drawer, beep);
    }

    void load(Settings s) {
        copies.getValueFactory().setValue(s.copies);
        feed.getValueFactory().setValue(s.feedLines);
        cut.setValue(s.cutMode);
        highlight.setSelected(s.highlightOrderNumber);
        autoPrint.setSelected(s.autoPrint);
        drawer.setSelected(s.openDrawer);
        beep.setSelected(s.beep);
    }

    void applyTo(Settings s) {
        s.copies = copies.getValue();
        s.feedLines = feed.getValue();
        s.cutMode = cut.getValue();
        s.highlightOrderNumber = highlight.isSelected();
        s.autoPrint = autoPrint.isSelected();
        s.openDrawer = drawer.isSelected();
        s.beep = beep.isSelected();
    }
}
