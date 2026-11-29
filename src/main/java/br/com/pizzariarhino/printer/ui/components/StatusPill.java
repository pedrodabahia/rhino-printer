package br.com.pizzariarhino.printer.ui.components;

import javafx.scene.control.Label;

/** Etiqueta colorida de status: verde (ok), amarela (aviso), vermelha (erro) ou cinza. */
public class StatusPill extends Label {

    /** Cor da etiqueta. */
    public enum Tone { OK, WARN, ERROR, NEUTRAL }

    public StatusPill() {
        getStyleClass().add("pill");
        set(Tone.NEUTRAL, "");
    }

    public void set(Tone tone, String text) {
        setText(text);
        getStyleClass().removeAll("pill-ok", "pill-warn", "pill-error", "pill-neutral");
        getStyleClass().add("pill-" + tone.name().toLowerCase());
    }
}
