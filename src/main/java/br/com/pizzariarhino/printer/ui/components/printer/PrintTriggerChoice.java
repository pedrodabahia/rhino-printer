package br.com.pizzariarhino.printer.ui.components.printer;

import br.com.pizzariarhino.printer.config.PrintTrigger;
import br.com.pizzariarhino.printer.ui.components.Forms;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;

/**
 * Escolha de quando a loja imprime sozinha: ao aceitar o pedido ou assim que ele chega.
 * Usado no assistente e na tela de configurações da impressora.
 */
public class PrintTriggerChoice extends VBox {

    private final ToggleGroup group = new ToggleGroup();
    private final RadioButton onAccept = radio(PrintTrigger.ON_ACCEPT);
    private final RadioButton onReceive = radio(PrintTrigger.ON_RECEIVE);

    public PrintTriggerChoice() {
        super(8);
        getChildren().addAll(onAccept, Forms.hint("     A comanda sai quando alguém aceita o pedido no painel (tira de \"Novo\")."),
                onReceive, Forms.hint("     A comanda sai na hora em que o pedido entra, antes de alguém aceitar. "
                        + "Se o pedido for cancelado depois, a comanda já terá saído."),
                Forms.hint("Vale para todas as impressoras desta loja e fica salvo na API."));
        onAccept.setSelected(true);
    }

    private RadioButton radio(PrintTrigger t) {
        RadioButton r = new RadioButton(t.toString());
        r.setUserData(t);
        r.setToggleGroup(group);
        r.getStyleClass().add("bold");
        return r;
    }

    public void set(PrintTrigger t) {
        (t == PrintTrigger.ON_RECEIVE ? onReceive : onAccept).setSelected(true);
    }

    public PrintTrigger get() {
        return onReceive.isSelected() ? PrintTrigger.ON_RECEIVE : PrintTrigger.ON_ACCEPT;
    }
}
