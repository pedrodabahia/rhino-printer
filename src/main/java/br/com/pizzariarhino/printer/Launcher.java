package br.com.pizzariarhino.printer;

import br.com.pizzariarhino.printer.config.AppPaths;
import br.com.pizzariarhino.printer.system.SingleInstance;
import javafx.application.Application;

/**
 * Ponto de entrada do executável.
 * Fica fora de {@link App} (que estende {@code Application}) para o JavaFX rodar pelo classpath,
 * como no instalador gerado pelo jpackage.
 */
public final class Launcher {

    private Launcher() {
    }

    /** Prepara as pastas e o log, garante instância única e abre a interface. */
    public static void main(String[] args) {
        AppPaths paths = AppPaths.resolve();
        // o logback.xml lê esta propriedade: precisa existir antes do primeiro logger
        System.setProperty("rhino.logDir", paths.logsDir().toString());

        SingleInstance instance = new SingleInstance(paths.dataDir());
        if (!instance.acquire()) {
            // já existe uma aberta: ela foi avisada para trazer a janela para frente
            System.exit(0);
            return;
        }
        App.prepare(paths, instance, StartOptions.parse(args));
        Application.launch(App.class, args);
    }
}
