package br.com.pizzariarhino.printer.ui.history.modal;

import br.com.pizzariarhino.printer.history.HistoryRecord;
import br.com.pizzariarhino.printer.ui.components.Theme;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/** Mostra a comanda guardada de um pedido, com o botão Reimprimir. */
public class TicketDialog {

    private final HistoryRecord record;
    private final Runnable onReprint;

    public TicketDialog(HistoryRecord record, Runnable onReprint) {
        this.record = record;
        this.onReprint = onReprint;
    }

    public void show() {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Pedido #" + record.orderId());
        d.setHeaderText(null);
        Theme.apply(d.getDialogPane());

        VBox box = new VBox(10);
        String info = record.status() + (record.failReason() != null ? " — " + record.failReason() : "")
                + " · " + record.reasonLabel() + (record.requestedBy() != null ? " (" + record.requestedBy() + ")" : "");
        box.getChildren().add(new Label(info));
        if (record.ticket() == null) {
            Label gone = new Label("A comanda completa não está mais guardada: o prazo de retenção passou e os dados do "
                    + "cliente foram anonimizados (LGPD).");
            gone.setWrapText(true);
            gone.setMaxWidth(420);
            box.getChildren().add(gone);
        } else {
            TextArea text = new TextArea(record.ticket());
            text.setEditable(false);
            text.getStyleClass().add("ticket");
            text.setPrefColumnCount(50);
            text.setPrefRowCount(28);
            box.getChildren().add(text);
        }
        d.getDialogPane().setContent(box);

        ButtonType reprint = new ButtonType("Reimprimir", ButtonBar.ButtonData.OK_DONE);
        ButtonType close = new ButtonType("Fechar", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().addAll(reprint, close);
        d.getDialogPane().lookupButton(reprint).setDisable(record.ticket() == null);
        d.showAndWait().filter(reprint::equals).ifPresent(b -> onReprint.run());
    }
}
