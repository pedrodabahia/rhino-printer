package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/** Campo de senha com a opção "mostrar" (para colar a chave {@code rhp_...}). */
public class SecretField extends HBox {

    private final PasswordField hidden = new PasswordField();
    private final TextField visible = new TextField();

    public SecretField(String prompt) {
        super(8);
        hidden.setPromptText(prompt);
        visible.setPromptText(prompt);
        visible.textProperty().bindBidirectional(hidden.textProperty());
        visible.setVisible(false);
        visible.setManaged(false);
        CheckBox show = new CheckBox("mostrar");
        show.selectedProperty().addListener((o, a, on) -> {
            visible.setVisible(on);
            visible.setManaged(on);
            hidden.setVisible(!on);
            hidden.setManaged(!on);
        });
        HBox.setHgrow(hidden, Priority.ALWAYS);
        HBox.setHgrow(visible, Priority.ALWAYS);
        getChildren().addAll(hidden, visible, show);
    }

    public String getText() {
        return hidden.getText() == null ? "" : hidden.getText().trim();
    }

    public void clear() {
        hidden.clear();
    }
}
