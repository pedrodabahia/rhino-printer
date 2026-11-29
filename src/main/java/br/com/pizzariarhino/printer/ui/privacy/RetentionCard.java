package br.com.pizzariarhino.printer.ui.privacy;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.Fx;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

/** Prazo de retenção da comanda completa (1, 7, 15 ou 30 dias) e "aplicar agora". */
class RetentionCard extends Card {

    private final ComboBox<Integer> days = new ComboBox<>(FXCollections.observableArrayList(1, 7, 15, 30));

    RetentionCard(AppContext ctx, Runnable afterChange) {
        super("Retenção dos dados");
        GridPane g = Forms.grid();
        Forms.row(g, "Comanda completa por", new HBox(8, days, new javafx.scene.control.Label("dias")));
        Button save = new Button("Salvar e aplicar agora");
        save.setOnAction(e -> {
            int d = days.getValue();
            ctx.settings().update(s -> s.fullRetentionDays = d);
            Fx.background(() -> ctx.retention().runOnce(), r -> {
                Dialogs.info("Retenção", "Prazo salvo. " + r.anonymized() + " registro(s) anonimizado(s), " + r.deleted() + " apagado(s).");
                afterChange.run();
            }, err -> Dialogs.error("Retenção", err.getMessage()));
        });
        getChildren().addAll(g, Forms.hint("Depois do prazo: nome vira iniciais, telefone fica com os 4 últimos dígitos, "
                + "endereço, observações e a comanda são apagados. O registro anonimizado é apagado após "
                + ctx.settings().get().anonymizedRetentionDays + " dias. A verificação roda ao abrir e a cada 6 horas."), save);
    }

    void load(int current) {
        days.setValue(days.getItems().contains(current) ? current : 7);
    }
}
