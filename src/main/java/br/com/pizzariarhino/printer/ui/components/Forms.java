package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/** Formulário em duas colunas (rótulo | campo). */
public final class Forms {

    private Forms() {
    }

    public static GridPane grid() {
        GridPane g = new GridPane();
        g.getStyleClass().add("form");
        g.setHgap(12);
        g.setVgap(10);
        ColumnConstraints label = new ColumnConstraints();
        label.setMinWidth(170);
        ColumnConstraints field = new ColumnConstraints();
        field.setHgrow(Priority.ALWAYS);
        g.getColumnConstraints().addAll(label, field);
        return g;
    }

    /** Acrescenta uma linha. */
    public static void row(GridPane g, String label, Node field) {
        int r = g.getRowCount();
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        g.add(l, 0, r);
        g.add(field, 1, r);
    }

    /** Texto de ajuda pequeno, em cinza. */
    public static Label hint(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("hint");
        l.setWrapText(true);
        return l;
    }
}
