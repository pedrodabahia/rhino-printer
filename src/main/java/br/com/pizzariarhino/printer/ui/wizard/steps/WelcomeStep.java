package br.com.pizzariarhino.printer.ui.wizard.steps;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.lgpd.PrivacyNotice;
import br.com.pizzariarhino.printer.ui.wizard.WizardStep;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/** Passo 1: boas-vindas e aviso de privacidade com "Li e concordo". */
public class WelcomeStep implements WizardStep {

    private final AppContext ctx;
    private final TextArea notice = new TextArea();
    private final CheckBox agree = new CheckBox("Li e concordo com o aviso de privacidade");
    private final VBox root = new VBox(12);

    public WelcomeStep(AppContext ctx) {
        this.ctx = ctx;
        Label intro = new Label("Este programa fica ligado no computador da loja e imprime sozinho, na impressora térmica, "
                + "cada pedido aceito (site e balcão). Em poucos passos você conecta à pizzaria e escolhe a impressora.");
        intro.setWrapText(true);
        notice.setEditable(false);
        notice.setWrapText(true);
        notice.setPrefRowCount(14);
        agree.getStyleClass().add("bold");
        root.getChildren().addAll(intro, notice, agree);
    }

    @Override
    public String title() {
        return "Bem-vindo ao Rhino Printer";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void enter(Settings draft) {
        notice.setText(PrivacyNotice.load(ctx.paths().privacyNoticeOverride(), draft.fullRetentionDays, draft.anonymizedRetentionDays));
        agree.setSelected(draft.privacyAccepted);
    }

    @Override
    public String commit(Settings draft) {
        if (!agree.isSelected()) return "Para continuar, marque \"Li e concordo\".";
        draft.privacyAccepted = true;
        return null;
    }
}
