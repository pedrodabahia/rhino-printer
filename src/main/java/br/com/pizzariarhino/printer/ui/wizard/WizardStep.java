package br.com.pizzariarhino.printer.ui.wizard;

import br.com.pizzariarhino.printer.config.Settings;
import javafx.scene.Node;

/** Um passo do assistente de primeira configuração. */
public interface WizardStep {

    String title();

    Node root();

    /**
     * Confere e copia o que foi preenchido para o rascunho.
     *
     * @return mensagem de erro, ou nulo para poder avançar
     */
    String commit(Settings draft);

    /** Chamado quando o passo aparece (o rascunho já tem o que os passos anteriores gravaram). */
    default void enter(Settings draft) {
    }
}
