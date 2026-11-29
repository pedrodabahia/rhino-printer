package br.com.pizzariarhino.printer.ui.components;

import br.com.pizzariarhino.printer.api.ApiClient;
import br.com.pizzariarhino.printer.api.dto.PrinterIdentity;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Supplier;

/**
 * Endereço da API + chave + botão "Testar conexão" (chama {@code /printer/me}).
 * Usado no assistente e na tela Conexão.
 */
public class ConnectionTestBox extends VBox {

    private final TextField url = new TextField();
    private final SecretField key = new SecretField("rhp_...");
    private final StatusPill result = new StatusPill();
    private final ApiClient api;
    private final Supplier<String> fallbackKey;
    private PrinterIdentity identity;

    /**
     * @param fallbackKey chave já salva, usada no teste se o campo estiver vazio (pode devolver nulo)
     */
    public ConnectionTestBox(ApiClient api, String currentUrl, Supplier<String> fallbackKey, String keyHint) {
        super(10);
        this.api = api;
        this.fallbackKey = fallbackKey;
        url.setText(currentUrl);
        url.setPromptText("http://localhost:4000/api");

        Button test = new Button("Testar conexão");
        test.setOnAction(e -> test());
        result.setVisible(false);

        GridPane g = Forms.grid();
        Forms.row(g, "Endereço da API", url);
        Forms.row(g, "Chave da impressora", key);
        getChildren().addAll(g, Forms.hint(keyHint), new HBox(10, test, result));
    }

    private void test() {
        String k = keyToUse();
        if (k.isEmpty()) {
            showResult(StatusPill.Tone.ERROR, "Informe a chave rhp_...");
            return;
        }
        String base = baseUrl();
        showResult(StatusPill.Tone.NEUTRAL, "Testando…");
        Fx.background(() -> api.me(base, k), me -> {
            identity = me;
            showResult(StatusPill.Tone.OK, me.describe());
        }, err -> {
            identity = null;
            showResult(StatusPill.Tone.ERROR, err.getMessage());
        });
    }

    private void showResult(StatusPill.Tone tone, String text) {
        result.setVisible(true);
        result.set(tone, text);
    }

    /** Chave digitada, ou a salva se o campo estiver vazio. */
    public String keyToUse() {
        String typed = key.getText();
        if (!typed.isEmpty()) return typed;
        String saved = fallbackKey.get();
        return saved == null ? "" : saved;
    }

    /** O que foi digitado no campo da chave (vazio = manter a atual). */
    public String typedKey() {
        return key.getText();
    }

    public void clearKey() {
        key.clear();
    }

    /** Endereço sem barra final. */
    public String baseUrl() {
        String u = url.getText() == null ? "" : url.getText().trim();
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    /** Resultado do último teste bem-sucedido (nulo se não testou ou falhou). */
    public PrinterIdentity identity() {
        return identity;
    }

    public Label resultLabel() {
        return result;
    }
}
