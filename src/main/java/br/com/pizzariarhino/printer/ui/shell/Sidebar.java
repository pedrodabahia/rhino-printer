package br.com.pizzariarhino.printer.ui.shell;

import br.com.pizzariarhino.printer.ui.components.View;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/** Menu lateral: marca no topo e um botão por tela. */
class Sidebar extends VBox {

    private final ToggleGroup group = new ToggleGroup();
    Sidebar(List<View> views, Consumer<View> onSelect, String version) {
        getStyleClass().add("sidebar");
        Label brand = new Label("RHINO");
        brand.getStyleClass().add("brand");
        Label sub = new Label("Impressão automática");
        sub.getStyleClass().add("brand-sub");
        getChildren().addAll(brand, sub);

        for (View v : views) {
            ToggleButton b = new ToggleButton(v.title());
            b.getStyleClass().add("nav-button");
            b.setToggleGroup(group);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setUserData(v);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true); // não deixa desmarcar
                onSelect.accept(v);
            });
            getChildren().add(b);
        }
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label ver = new Label("versão " + version);
        ver.getStyleClass().add("brand-sub");
        getChildren().addAll(spacer, ver);
    }

    /** Marca o botão da tela (quando a navegação vem de fora do menu). */
    void select(View v) {
        group.getToggles().stream().filter(t -> t.getUserData() == v).findFirst().ifPresent(t -> t.setSelected(true));
    }
}
