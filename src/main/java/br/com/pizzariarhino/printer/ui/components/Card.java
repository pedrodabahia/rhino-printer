package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Caixa branca com título, usada para agrupar informações nas telas. */
public class Card extends VBox {

    public Card(String title, Node... content) {
        super(10);
        getStyleClass().add("card");
        if (title != null) {
            Label t = new Label(title);
            t.getStyleClass().add("card-title");
            getChildren().add(t);
        }
        getChildren().addAll(content);
    }
}
