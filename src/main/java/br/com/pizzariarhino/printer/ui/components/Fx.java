package br.com.pizzariarhino.printer.ui.components;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Atalhos de threads do JavaFX. */
public final class Fx {

    private Fx() {
    }

    /** Roda na thread do JavaFX (direto, se já estiver nela). */
    public static void later(Runnable r) {
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }

    /** Roda {@code work} fora da tela (virtual thread) e devolve o resultado ou o erro na thread do JavaFX. */
    public static <T> void background(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Thread.ofVirtual().name("ui-task").start(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Throwable t) {
                Platform.runLater(() -> onError.accept(t));
            }
        });
    }
}
