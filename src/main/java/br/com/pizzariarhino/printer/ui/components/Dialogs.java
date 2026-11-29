package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;

import java.util.Optional;

/** Caixas de diálogo padrão (mensagem, erro, confirmação), já com o CSS da aplicação. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void info(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    public static void error(String title, String message) {
        show(Alert.AlertType.ERROR, title, message == null ? "Erro inesperado" : message);
    }

    /** Pergunta Sim/Não. {@code true} = sim. */
    public static boolean confirm(String title, String message) {
        ButtonType yes = new ButtonType("Sim", ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType("Não", ButtonBar.ButtonData.NO);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, message, yes, no);
        style(a, title);
        return a.showAndWait().filter(yes::equals).isPresent();
    }

    /** Pede um texto; vazio se cancelado. */
    public static Optional<String> prompt(String title, String message) {
        TextInputDialog d = new TextInputDialog();
        d.setTitle(title);
        d.setHeaderText(null);
        d.setContentText(message);
        Theme.apply(d.getDialogPane());
        return d.showAndWait();
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert a = new Alert(type, message, ButtonType.OK);
        style(a, title);
        a.showAndWait();
    }

    private static void style(Alert a, String title) {
        a.setTitle(title);
        a.setHeaderText(null);
        Theme.apply(a.getDialogPane());
    }
}
