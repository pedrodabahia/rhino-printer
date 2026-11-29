package br.com.pizzariarhino.printer;

import br.com.pizzariarhino.printer.config.AppPaths;
import br.com.pizzariarhino.printer.system.SingleInstance;
import br.com.pizzariarhino.printer.system.tray.TrayActions;
import br.com.pizzariarhino.printer.system.tray.TrayController;
import br.com.pizzariarhino.printer.ui.components.Dialogs;
import br.com.pizzariarhino.printer.ui.components.Fx;
import br.com.pizzariarhino.printer.ui.shell.MainWindow;
import br.com.pizzariarhino.printer.ui.wizard.SetupWizard;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aplicação JavaFX: decide entre o assistente de primeira configuração e o painel,
 * instala o ícone da bandeja e cuida do "fechar = minimizar para a bandeja".
 */
public class App extends Application implements TrayActions {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private static AppPaths paths;
    private static SingleInstance instance;
    private static StartOptions options;

    private AppContext ctx;
    private TrayController tray;
    private MainWindow main;
    private boolean exiting;

    /** Recebe o que o {@link Launcher} preparou antes de {@code Application.launch}. */
    static void prepare(AppPaths p, SingleInstance i, StartOptions o) {
        paths = p;
        instance = i;
        options = o;
    }

    @Override
    public void start(Stage stage) {
        Platform.setImplicitExit(false);
        log.info("Rhino Printer iniciando (dados em {})", paths.dataDir());
        ctx = AppContext.create(paths);
        ctx.start();

        tray = new TrayController(this, ctx.status(), ctx.jobs().isPaused());
        boolean hasTray = tray.install();
        instance.onShowRequest(() -> Platform.runLater(this::openDashboard));

        main = new MainWindow(stage, ctx, hasTray, this::requestExit);
        if (needsSetup()) {
            new SetupWizard(ctx, main::show).show();
        } else if (options.minimized() && hasTray) {
            log.info("Iniciado minimizado na bandeja");
        } else if (ctx.settings().get().startMinimized && hasTray) {
            log.info("Iniciado minimizado (configuração)");
        } else {
            main.show();
        }
    }

    private boolean needsSetup() {
        return !ctx.settings().get().setupCompleted || ctx.secrets().key().isEmpty();
    }

    @Override
    public void openDashboard() {
        Fx.later(() -> {
            if (needsSetup() && !main.isShowing()) {
                new SetupWizard(ctx, main::show).show();
            } else {
                main.show();
            }
        });
    }

    @Override
    public void togglePause() {
        ctx.jobs().setPaused(!ctx.jobs().isPaused());
    }

    @Override
    public void printTestPage() {
        Fx.background(() -> {
            ctx.printer().printTestPage(ctx.settings().get());
            return null;
        }, ok -> {
        }, err -> Dialogs.error("Página de teste", err.getMessage()));
    }

    @Override
    public void requestExit() {
        Fx.later(() -> {
            if (exiting) return;
            if (Dialogs.confirm("Sair do Rhino Printer",
                    "Ao sair, os pedidos NÃO serão impressos automaticamente até abrir de novo. Sair mesmo?")) {
                exit();
            }
        });
    }

    private void exit() {
        exiting = true;
        tray.uninstall();
        Thread.ofPlatform().name("shutdown").start(() -> {
            try {
                ctx.shutdown();
            } finally {
                instance.release();
                Platform.exit();
                System.exit(0);
            }
        });
    }
}
