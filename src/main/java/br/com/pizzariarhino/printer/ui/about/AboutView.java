package br.com.pizzariarhino.printer.ui.about;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.system.OsInfo;
import br.com.pizzariarhino.printer.ui.components.Card;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Forms;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.components.View;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;

/** Sobre: versão, pasta de dados, abrir logs e exportar diagnóstico (sem chave e sem dados pessoais). */
public class AboutView implements View {

    private final AppContext ctx;
    private final VBox root = new VBox(16);

    public AboutView(AppContext ctx) {
        this.ctx = ctx;
        GridPane g = Forms.grid();
        Forms.row(g, "Versão", new Label(OsInfo.appVersion()));
        Forms.row(g, "Java", new Label(System.getProperty("java.version")));
        Label dir = new Label(ctx.paths().dataDir().toString());
        dir.setWrapText(true);
        Forms.row(g, "Pasta de dados", dir);

        Button openData = new Button("Abrir pasta de dados");
        openData.setOnAction(e -> open(ctx.paths().dataDir()));
        Button openLogs = new Button("Abrir pasta de logs");
        openLogs.setOnAction(e -> open(ctx.paths().logsDir()));
        Button diag = new Button("Exportar diagnóstico");
        diag.getStyleClass().add("primary");
        diag.setOnAction(e -> exportDiagnostics());

        root.getChildren().addAll(
                new Card("Rhino Printer", Forms.hint("Imprime automaticamente as comandas dos pedidos aceitos da sua loja."), g),
                new Card("Suporte", new HBox(10, openData, openLogs, diag),
                        Forms.hint("O diagnóstico é um .zip com os logs e a configuração. Não leva a chave da impressora "
                                + "nem os dados dos clientes.")));
    }

    @Override
    public String title() {
        return "Sobre";
    }

    @Override
    public Node root() {
        return root;
    }

    private void open(Path dir) {
        Thread.ofVirtual().start(() -> {
            try {
                Desktop.getDesktop().open(dir.toFile());
            } catch (Exception e) {
                Fx.later(() -> Dialogs.info("Pasta", dir.toString()));
            }
        });
    }

    private void exportDiagnostics() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Salvar diagnóstico");
        fc.setInitialFileName("rhino-printer-diagnostico-" + LocalDate.now() + ".zip");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Arquivo zip", "*.zip"));
        File f = fc.showSaveDialog(root.getScene().getWindow());
        if (f == null) return;
        Fx.background(() -> {
            ctx.diagnostics().export(f.toPath(), ctx.settings().get(), ctx.status(), ctx.acks().size());
            return null;
        }, ok -> Dialogs.info("Diagnóstico", "Gravado em " + f), err -> Dialogs.error("Diagnóstico", err.getMessage()));
    }
}
