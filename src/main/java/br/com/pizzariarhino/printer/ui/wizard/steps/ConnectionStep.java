package br.com.pizzariarhino.printer.ui.wizard.steps;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.ConnectionTestBox;
import br.com.pizzariarhino.printer.ui.wizard.WizardStep;
import javafx.scene.Node;

/** Passo 2: endereço da API e chave, com "Testar conexão" obrigatório. */
public class ConnectionStep implements WizardStep {

    private final ConnectionTestBox box;
    private String key;

    public ConnectionStep(AppContext ctx) {
        box = new ConnectionTestBox(ctx.api(), ctx.settings().get().apiBase(), () -> ctx.secrets().key().orElse(null),
                "A chave é criada pelo dono no painel web, em Impressoras, e começa com rhp_. "
                        + "Se a API roda em outro computador da rede, use http://<ip-do-servidor>:4000/api.");
    }

    @Override
    public String title() {
        return "Conectar à pizzaria";
    }

    @Override
    public Node root() {
        return box;
    }

    @Override
    public String commit(Settings draft) {
        String k = box.keyToUse();
        if (k.isEmpty()) return "Cole a chave da impressora (rhp_...).";
        if (!k.startsWith("rhp_")) return "A chave da impressora começa com rhp_.";
        if (box.identity() == null) return "Clique em \"Testar conexão\" e aguarde a confirmação da loja.";
        draft.apiUrl = box.baseUrl();
        // já traz a escolha atual da loja (ao aceitar / ao chegar) para o passo da impressora
        if (box.identity().printTrigger() != null) draft.printTrigger = box.identity().printTrigger();
        key = k;
        return null;
    }

    /** A chave testada (para salvar ao concluir). */
    public String key() {
        return key;
    }
}
