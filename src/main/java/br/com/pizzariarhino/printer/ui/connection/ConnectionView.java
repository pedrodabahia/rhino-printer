package br.com.pizzariarhino.printer.ui.connection;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.ConnectionTestBox;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.View;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Tela Conexão: endereço da API, troca de chave (com teste), iniciar com o Windows e minimizado. */
public class ConnectionView implements View {

    private final AppContext ctx;
    private final VBox root = new VBox(16);
    private final Label currentKey = new Label();
    private final CheckBox autoStart = new CheckBox("Iniciar com o Windows");
    private final CheckBox minimized = new CheckBox("Iniciar minimizado (só na bandeja)");
    private ConnectionTestBox box;
    private final Card apiCard = new Card("API da pizzaria");

    public ConnectionView(AppContext ctx) {
        this.ctx = ctx;
        Button saveStartup = new Button("Salvar");
        saveStartup.setOnAction(e -> saveStartup());
        Card startup = new Card("Inicialização", autoStart, minimized, saveStartup);
        if (!ctx.autoStart().isSupported()) {
            startup.getChildren().add(Forms.hint("O início automático só funciona na versão instalada pelo .exe."));
        }
        root.getChildren().addAll(apiCard, startup);
    }

    @Override
    public String title() {
        return "Conexão";
    }

    @Override
    public Node root() {
        return root;
    }

    @Override
    public void onShow() {
        box = new ConnectionTestBox(ctx.api(), ctx.settings().get().apiBase(), () -> ctx.secrets().key().orElse(null),
                "Deixe a chave em branco para manter a atual. Chaves novas são criadas no painel web, em Impressoras.");
        currentKey.setText("Chave atual: " + ctx.secrets().masked().orElse("nenhuma"));
        Button save = new Button("Salvar conexão");
        save.getStyleClass().add("primary");
        save.setOnAction(e -> saveConnection());
        apiCard.getChildren().setAll(apiCard.getChildren().getFirst(), currentKey, box, new HBox(10, save));
        autoStart.setSelected(ctx.autoStart().isSupported() ? ctx.autoStart().isEnabled() : ctx.settings().get().startWithWindows);
        minimized.setSelected(ctx.settings().get().startMinimized);
    }

    private void saveConnection() {
        String url = box.baseUrl();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Dialogs.error("Conexão", "O endereço deve começar com http:// ou https://");
            return;
        }
        String typed = box.typedKey();
        if (!typed.isEmpty() && !typed.startsWith("rhp_")) {
            Dialogs.error("Conexão", "A chave da impressora começa com rhp_");
            return;
        }
        try {
            boolean urlChanged = !url.equals(ctx.settings().get().apiBase());
            if (urlChanged) ctx.settings().update(s -> s.apiUrl = url); // reconecta sozinho
            if (!typed.isEmpty()) ctx.changeKey(typed);
            else if (!urlChanged) ctx.reconnectNow();
            box.clearKey();
            currentKey.setText("Chave atual: " + ctx.secrets().masked().orElse("nenhuma"));
            Dialogs.info("Conexão", "Salvo. Conectando…");
        } catch (Exception e) {
            Dialogs.error("Conexão", "Não foi possível salvar a chave: " + e.getMessage());
        }
    }

    private void saveStartup() {
        boolean on = autoStart.isSelected();
        ctx.settings().update(s -> {
            s.startWithWindows = on;
            s.startMinimized = minimized.isSelected();
        });
        if (ctx.autoStart().isSupported() && !ctx.autoStart().apply(on)) {
            Dialogs.error("Inicialização", "Não foi possível alterar o início automático no Windows.");
            return;
        }
        Dialogs.info("Inicialização", "Salvo.");
    }
}
