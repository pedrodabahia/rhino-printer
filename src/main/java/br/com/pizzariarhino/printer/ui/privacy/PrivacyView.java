package br.com.pizzariarhino.printer.ui.privacy;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.lgpd.PrivacyNotice;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.View;
import br.com.pizzariarhino.printer.ui.privacy.modal.DeleteAllDialog;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/** Privacidade (LGPD): aviso, retenção, direitos do titular, apagar tudo e log de auditoria. */
public class PrivacyView implements View {

    private final AppContext ctx;
    private final VBox root = new VBox(16);
    private final TextArea notice = new TextArea();
    private final RetentionCard retention;
    private final AuditCard audit = new AuditCard();

    public PrivacyView(AppContext ctx) {
        this.ctx = ctx;
        notice.setEditable(false);
        notice.setWrapText(true);
        notice.setPrefRowCount(10);
        retention = new RetentionCard(ctx, this::reloadAudit);
        SubjectRightsCard rights = new SubjectRightsCard(ctx, this::reloadAudit);

        Button deleteAll = new Button("Apagar todo o histórico local");
        deleteAll.getStyleClass().add("danger");
        deleteAll.setOnAction(e -> deleteAll());

        root.getChildren().addAll(
                new Card("Aviso de privacidade", notice,
                        Forms.hint("Para personalizar, crie o arquivo " + ctx.paths().privacyNoticeOverride() + ".")),
                retention, rights,
                new Card("Apagar tudo", Forms.hint("Remove todos os pedidos guardados neste computador."), deleteAll),
                audit);
    }

    @Override
    public String title() {
        return "Privacidade (LGPD)";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        var s = ctx.settings().get();
        notice.setText(PrivacyNotice.load(ctx.paths().privacyNoticeOverride(), s.fullRetentionDays, s.anonymizedRetentionDays));
        retention.load(s.fullRetentionDays);
        reloadAudit();
    }

    private void reloadAudit() {
        Fx.background(() -> ctx.privacy().auditTrail(), audit::load, err -> {
        });
    }

    private void deleteAll() {
        if (!DeleteAllDialog.confirm()) return;
        Fx.background(() -> ctx.privacy().deleteAll(), n -> {
            Dialogs.info("Apagar tudo", n + " registro(s) apagado(s).");
            reloadAudit();
        }, err -> Dialogs.error("Apagar tudo", err.getMessage()));
    }
}
