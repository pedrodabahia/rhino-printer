package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.Node;

/** Uma tela do menu lateral. */
public interface View {

    /** Título no menu e no topo da tela. */
    String title();

    Node root();

    /** Chamado sempre que a tela aparece (para recarregar dados). */
    default void onShow() {
    }
}
