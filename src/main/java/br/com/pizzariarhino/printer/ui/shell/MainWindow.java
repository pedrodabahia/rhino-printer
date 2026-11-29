package br.com.pizzariarhino.printer.ui.shell;

import br.com.pizzariarhino.printer.AppContext;
import br.com.pizzariarhino.printer.system.OsInfo;
import br.com.pizzariarhino.printer.ui.about.AboutView;
import br.com.pizzariarhino.printer.ui.components.Theme;
import br.com.pizzariarhino.printer.ui.components.View;
import br.com.pizzariarhino.printer.ui.connection.ConnectionView;
import br.com.pizzariarhino.printer.ui.dashboard.DashboardView;
import br.com.pizzariarhino.printer.ui.history.HistoryView;
import br.com.pizzariarhino.printer.ui.privacy.PrivacyView;
import br.com.pizzariarhino.printer.ui.settings.PrinterSettingsView;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;

/**
 * Janela principal: menu lateral + tela escolhida. Fechar a janela só esconde (fica na bandeja);
 * sair de verdade é pelo menu da bandeja.
 */
public class MainWindow {

    private final Stage stage;
    private final BorderPane layout = new BorderPane();
    private final Label title = new Label();
    private final VBox content = new VBox(16);
    private final Sidebar sidebar;
    private final View dashboard;
    private View current;

    public MainWindow(Stage stage, AppContext ctx, boolean hasTray, Runnable requestExit) {
        this.stage = stage;
        this.dashboard = new DashboardView(ctx);
        List<View> views = List.of(
                dashboard,
                new HistoryView(ctx),
                new PrinterSettingsView(ctx),
                new ConnectionView(ctx),
                new PrivacyView(ctx),
                new AboutView(ctx));
        sidebar = new Sidebar(views, this::open, OsInfo.appVersion());

        title.getStyleClass().add("page-title");
        content.getStyleClass().add("content");
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        layout.setLeft(sidebar);
        layout.setCenter(scroll);

        Scene scene = new Scene(layout, 1080, 720);
        Theme.apply(scene);
        Theme.icon(stage);
        stage.setScene(scene);
        stage.setTitle("Rhino Printer");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setOnCloseRequest(e -> {
            if (hasTray) {
                e.consume();
                stage.hide();
            } else {
                e.consume();
                requestExit.run();
            }
        });
        open(dashboard);
    }

    private void open(View v) {
        current = v;
        sidebar.select(v);
        title.setText(v.title());
        content.getChildren().setAll(title, v.root());
        v.onShow();
    }

    /** Mostra (ou traz para frente) a janela, no painel. */
    public void show() {
        if (!stage.isShowing()) open(current == null ? dashboard : current);
        stage.show();
        stage.setIconified(false);
        stage.toFront();
        stage.requestFocus();
    }

    public boolean isShowing() {
        return stage.isShowing();
    }
}
