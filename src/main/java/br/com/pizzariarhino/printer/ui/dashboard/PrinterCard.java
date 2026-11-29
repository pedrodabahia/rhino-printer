package br.com.pizzariarhino.printer.ui.dashboard;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.status.PrinterHealth;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.StatusPill;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

/** Cartão "Impressora": pronta/erro e o botão Pausar/Retomar impressão. */
class PrinterCard extends Card {

    private final AppContext ctx;
    private final StatusPill pill = new StatusPill();
    private final Label message = new Label();
    private final Label pausedLabel = new Label("IMPRESSÃO PAUSADA — os pedidos ficam guardados até retomar");
    private final Button pause = new Button();

    PrinterCard(AppContext ctx) {
        super("Impressora");
        this.ctx = ctx;
        message.setWrapText(true);
        pausedLabel.getStyleClass().add("paused-banner");
        pausedLabel.setWrapText(true);
        pause.setOnAction(e -> ctx.jobs().setPaused(!ctx.jobs().isPaused()));
        getChildren().addAll(pill, message, pausedLabel, new HBox(8, pause));
    }

    void update(PrinterHealth h, boolean paused) {
        pill.set(h.ok() ? StatusPill.Tone.OK : StatusPill.Tone.ERROR, h.ok() ? "Pronta" : "Erro");
        message.setText(h.ok() ? describe() : h.message());
        pausedLabel.setVisible(paused);
        pausedLabel.setManaged(paused);
        pause.setText(paused ? "Retomar impressão" : "Pausar impressão");
        pause.getStyleClass().removeAll("primary");
        if (paused) pause.getStyleClass().add("primary");
    }

    private String describe() {
        var s = ctx.settings().get();
        String where = switch (s.printerMode) {
            case WINDOWS -> s.windowsPrinterName == null ? "nenhuma escolhida" : s.windowsPrinterName + " (USB)";
            case NETWORK -> s.networkHost + ":" + s.networkPort;
            case FILE -> "arquivo .txt (teste)";
        };
        String when = s.printTrigger == br.com.pizzariarhino.printer.config.PrintTrigger.ON_RECEIVE
                ? "imprime assim que o pedido chega" : "imprime ao aceitar o pedido";
        return where + " · " + s.width + " colunas · " + s.codePage.name() + "\n" + when;
    }
}
