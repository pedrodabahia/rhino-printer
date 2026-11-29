package br.com.pizzariarhino.printer.ui.privacy.modal;

import br.com.pizzariarhino.printer.ui.components.Dialogs;

/**
 * Confirmação dupla para apagar todo o histórico: primeiro Sim/Não, depois digitar APAGAR.
 */
public final class DeleteAllDialog {

    private DeleteAllDialog() {
    }

    /** {@code true} se a pessoa confirmou as duas vezes. */
    public static boolean confirm() {
        if (!Dialogs.confirm("Apagar todo o histórico",
                "Isto apaga TODO o histórico local de pedidos impressos deste computador. Não dá para desfazer. Continuar?")) {
            return false;
        }
        return Dialogs.prompt("Confirmação final", "Digite APAGAR para confirmar:")
                .map(s -> s.trim().equalsIgnoreCase("APAGAR"))
                .orElse(false);
    }
}
