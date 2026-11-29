package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.List;

import java.util.Objects;

/** Aplica a folha de estilos da marca ({@code css/app.css}) e o ícone das janelas. */
public final class Theme {

    private static final String CSS = Objects.requireNonNull(Theme.class.getResource("/css/app.css")).toExternalForm();

    private Theme() {
    }

    public static void apply(Scene scene) {
        scene.getStylesheets().add(CSS);
    }

    public static void apply(Parent node) {
        node.getStylesheets().add(CSS);
        if (node instanceof DialogPane pane) {
            // o diálogo só ganha janela depois de criado: põe o ícone quando ela aparecer
            pane.sceneProperty().addListener((o, a, scene) -> {
                if (scene != null && scene.getWindow() instanceof Stage st) icon(st);
            });
        }
    }

    /** Ícone da marca na barra de título e na barra de tarefas do Windows. */
    public static void icon(Stage stage) {
        if (stage.getIcons().isEmpty()) stage.getIcons().addAll(ICONS);
    }

    private static final List<Image> ICONS = List.of(16, 32, 48, 256).stream()
            .map(s -> new Image(Objects.requireNonNull(Theme.class.getResource("/icons/rhino-" + s + ".png")).toExternalForm()))
            .toList();
}
