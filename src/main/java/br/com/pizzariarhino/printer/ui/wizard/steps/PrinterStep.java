package br.com.pizzariarhino.printer.ui.wizard.steps;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.StatusPill;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.printer.PrintTriggerChoice;
import br.com.pizzariarhino.printer.ui.components.printer.PrinterForm;
import br.com.pizzariarhino.printer.ui.wizard.WizardStep;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Passo 3: quando imprimir (ao aceitar / ao chegar), impressora, largura, página de código e página de teste. */
public class PrinterStep implements WizardStep {

    private final AppContext ctx;
    private final VBox root = new VBox(12);
    private final StatusPill result = new StatusPill();
    private final PrintTriggerChoice trigger = new PrintTriggerChoice();
    private PrinterForm form;
    private Settings draft;

    public PrinterStep(AppContext ctx) {
        this.ctx = ctx;
    }

    @Override
    public String title() {
        return "Escolher a impressora";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void enter(Settings d) {
        this.draft = d;
        form = new PrinterForm(ctx.printer().windowsPrinters());
        form.load(d);
        trigger.set(d.printTrigger);
        Button test = new Button("Imprimir página de teste");
        test.setOnAction(e -> test());
        result.setVisible(false);
        root.getChildren().setAll(new Card("Quando imprimir", trigger), new Card("Impressora", form), new HBox(10, test, result),
                Forms.hint("Confira na página de teste se os acentos saem certos e se a régua da sua bobina cabe numa linha."));
    }

    private void test() {
        String error = form.validate();
        if (error != null) {
            Dialogs.error(title(), error);
            return;
        }
        Settings s = draft.copy();
        form.applyTo(s);
        result.setVisible(true);
        result.set(StatusPill.Tone.NEUTRAL, "Imprimindo…");
        Fx.background(() -> {
            ctx.printer().printTestPage(s);
            return null;
        }, ok -> result.set(StatusPill.Tone.OK, "Enviada. Saiu certinho?"), err -> result.set(StatusPill.Tone.ERROR, err.getMessage()));
    }

    @Override
    public String commit(Settings d) {
        String error = form.validate();
        if (error != null) return error;
        form.applyTo(d);
        d.printTrigger = trigger.get();
        return null;
    }
}
