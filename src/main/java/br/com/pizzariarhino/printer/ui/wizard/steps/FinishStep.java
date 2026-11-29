package br.com.pizzariarhino.printer.ui.wizard.steps;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.wizard.WizardStep;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Passo 4: "Iniciar com o Windows" (marcado por padrão) e concluir. */
public class FinishStep implements WizardStep {

    private final CheckBox autoStart = new CheckBox("Iniciar com o Windows (recomendado)");
    private final VBox root = new VBox(12);

    public FinishStep(AppContext ctx) {
        Label done = new Label("Tudo pronto! Ao concluir, o Rhino Printer conecta à loja e começa a imprimir os pedidos aceitos.");
        done.setWrapText(true);
        root.getChildren().addAll(done, autoStart,
                Forms.hint("Fechar a janela não desliga o programa: ele continua na bandeja, perto do relógio. "
                        + "Para sair de verdade, use o menu do ícone da bandeja."));
        if (!ctx.autoStart().isSupported()) {
            root.getChildren().add(Forms.hint("(O início automático só vale na versão instalada pelo .exe.)"));
        }
    }

    @Override
    public String title() {
        return "Concluir";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void enter(Settings draft) {
        autoStart.setSelected(draft.startWithWindows);
    }

    @Override
    public String commit(Settings draft) {
        draft.startWithWindows = autoStart.isSelected();
        return null;
    }
}
