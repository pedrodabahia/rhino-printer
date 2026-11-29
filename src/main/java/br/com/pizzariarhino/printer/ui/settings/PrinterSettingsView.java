package br.com.pizzariarhino.printer.ui.settings;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.StatusPill;
import br.com.pizzariarhino.printer.ui.components.View;
import br.com.pizzariarhino.printer.ui.components.printer.PrintTriggerChoice;
import br.com.pizzariarhino.printer.ui.components.printer.PrinterForm;
import br.com.pizzariarhino.printer.config.PrintTrigger;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Configurações da impressora: quando imprimir, onde imprimir, layout dos bytes e página de teste. */
public class PrinterSettingsView implements View {

    private final AppContext ctx;
    private final VBox root = new VBox(16);
    private final StatusPill result = new StatusPill();
    private PrinterForm printerForm;
    private final PrintOptionsForm options = new PrintOptionsForm();
    private final Card printerCard = new Card("Impressora");
    private final PrintTriggerChoice trigger = new PrintTriggerChoice();

    public PrinterSettingsView(AppContext ctx) {
        this.ctx = ctx;
        Button save = new Button("Salvar");
        save.getStyleClass().add("primary");
        save.setOnAction(e -> save());
        Button test = new Button("Imprimir página de teste");
        test.setOnAction(e -> testPage());
        Button refresh = new Button("Atualizar lista de impressoras");
        refresh.setOnAction(e -> onShow());
        result.setVisible(false);
        root.getChildren().addAll(new Card("Quando imprimir", trigger), printerCard, new Card("Comanda", options), new HBox(10, save, test, refresh, result));
    }

    @Override
    public String title() {
        return "Configurações da impressora";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        printerForm = new PrinterForm(ctx.printer().windowsPrinters());
        printerCard.getChildren().setAll(printerCard.getChildren().getFirst(), printerForm);
        Settings s = ctx.settings().get();
        printerForm.load(s);
        options.load(s);
        trigger.set(s.printTrigger);
    }

    private Settings edited() {
        Settings s = ctx.settings().get().copy();
        printerForm.applyTo(s);
        options.applyTo(s);
        return s;
    }

    private void save() {
        String error = printerForm.validate();
        if (error != null) {
            show(StatusPill.Tone.ERROR, error);
            return;
        }
        boolean wasPaused = ctx.jobs().isPaused();
        PrintTrigger before = ctx.settings().get().printTrigger;
        ctx.settings().replace(edited());
        boolean paused = ctx.jobs().isPaused();
        if (wasPaused != paused) ctx.jobs().setPaused(paused);
        PrintTrigger chosen = trigger.get();
        if (chosen == before) {
            show(StatusPill.Tone.OK, "Salvo");
            return;
        }
        // "quando imprimir" fica na API: só vale depois que ela confirmar
        show(StatusPill.Tone.NEUTRAL, "Salvando na API…");
        Fx.background(() -> {
            ctx.changePrintTrigger(chosen);
            return null;
        }, ok -> show(StatusPill.Tone.OK, "Salvo"), err -> {
            trigger.set(before);
            show(StatusPill.Tone.ERROR, "\"Quando imprimir\" não foi salvo");
            Dialogs.error("Quando imprimir", "Não foi possível gravar na API: " + err.getMessage()
                    + "\nAs outras configurações foram salvas.");
        });
    }

    private void testPage() {
        String error = printerForm.validate();
        if (error != null) {
            show(StatusPill.Tone.ERROR, error);
            return;
        }
        Settings s = edited();
        show(StatusPill.Tone.NEUTRAL, "Imprimindo…");
        Fx.background(() -> {
            ctx.printer().printTestPage(s);
            return null;
        }, ok -> show(StatusPill.Tone.OK, "Página de teste enviada"), err -> {
            show(StatusPill.Tone.ERROR, "Falhou");
            Dialogs.error("Página de teste", err.getMessage());
        });
    }

    private void show(StatusPill.Tone tone, String text) {
        result.setVisible(true);
        result.set(tone, text);
    }
}
