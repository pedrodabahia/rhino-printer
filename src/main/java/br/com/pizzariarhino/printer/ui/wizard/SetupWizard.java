package br.com.pizzariarhino.printer.ui.wizard;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.Theme;
import br.com.pizzariarhino.printer.ui.wizard.steps.ConnectionStep;
import br.com.pizzariarhino.printer.ui.wizard.steps.FinishStep;
import br.com.pizzariarhino.printer.ui.wizard.steps.PrinterStep;
import br.com.pizzariarhino.printer.ui.wizard.steps.WelcomeStep;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Assistente de primeira configuração: boas-vindas/LGPD → API e chave → impressora → início com o Windows.
 * Abre sozinho no primeiro uso ou quando não há chave salva.
 */
public class SetupWizard {

    private static final Logger log = LoggerFactory.getLogger(SetupWizard.class);

    private final AppContext ctx;
    private final Runnable onDone;
    private final Stage stage = new Stage();
    private final Settings draft;
    private final ConnectionStep connection;
    private final List<WizardStep> steps;
    private final BorderPane layout = new BorderPane();
    private final Label stepTitle = new Label();
    private final Label counter = new Label();
    private final Button back = new Button("Voltar");
    private final Button next = new Button("Avançar");
    private int index;

    public SetupWizard(AppContext ctx, Runnable onDone) {
        this.ctx = ctx;
        this.onDone = onDone;
        this.draft = ctx.settings().get().copy();
        this.connection = new ConnectionStep(ctx);
        this.steps = List.of(new WelcomeStep(ctx), connection, new PrinterStep(ctx), new FinishStep(ctx));

        Label brand = new Label("RHINO");
        brand.getStyleClass().add("brand");
        stepTitle.getStyleClass().add("page-title");
        counter.getStyleClass().add("hint");
        VBox header = new VBox(4, new HBox(16, brand, new VBox(stepTitle, counter)));
        header.getStyleClass().add("wizard-header");

        next.getStyleClass().add("primary");
        next.setDefaultButton(true);
        back.setOnAction(e -> go(index - 1));
        next.setOnAction(e -> advance());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(10, spacer, back, next);
        footer.getStyleClass().add("wizard-footer");

        layout.setTop(header);
        layout.setBottom(footer);
        layout.getStyleClass().add("wizard");
        Scene scene = new Scene(layout, 760, 620);
        Theme.apply(scene);
        Theme.icon(stage);
        stage.setScene(scene);
        stage.setTitle("Rhino Printer — configuração");
        stage.setOnCloseRequest(e -> {
            if (!Dialogs.confirm("Configuração", "Sair da configuração? A impressão automática só começa depois de concluir.")) {
                e.consume();
            }
        });
        go(0);
    }

    public void show() {
        stage.show();
        stage.toFront();
    }

    private void go(int i) {
        index = Math.max(0, Math.min(steps.size() - 1, i));
        WizardStep s = steps.get(index);
        s.enter(draft);
        stepTitle.setText(s.title());
        counter.setText("Passo " + (index + 1) + " de " + steps.size());
        VBox center = new VBox(s.root());
        center.getStyleClass().add("wizard-body");
        layout.setCenter(center);
        back.setDisable(index == 0);
        next.setText(index == steps.size() - 1 ? "Concluir" : "Avançar");
    }

    private void advance() {
        String error = steps.get(index).commit(draft);
        if (error != null) {
            Dialogs.error(steps.get(index).title(), error);
            return;
        }
        if (index < steps.size() - 1) go(index + 1);
        else finish();
    }

    /** Grava na API quando a loja imprime (com a chave testada) e depois salva tudo localmente. */
    private void finish() {
        next.setDisable(true);
        String base = draft.apiBase();
        String key = connection.key();
        Fx.background(() -> ctx.api().updatePrintTrigger(base, key, draft.printTrigger), me -> {
            next.setDisable(false);
            if (me.printTrigger() != null) draft.printTrigger = me.printTrigger();
            save();
        }, err -> {
            next.setDisable(false);
            Dialogs.error("Configuração", "Não foi possível gravar na API quando imprimir: " + err.getMessage());
        });
    }

    private void save() {
        try {
            draft.setupCompleted = true;
            ctx.settings().replace(draft);
            ctx.autoStart().apply(draft.startWithWindows);
            ctx.changeKey(connection.key());
            log.info("Assistente concluído");
            stage.setOnCloseRequest(null);
            stage.close();
            onDone.run();
        } catch (Exception e) {
            Dialogs.error("Configuração", "Não foi possível salvar: " + e.getMessage());
        }
    }
}
