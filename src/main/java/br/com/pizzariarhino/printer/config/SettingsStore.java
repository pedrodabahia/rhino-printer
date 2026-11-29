package br.com.pizzariarhino.printer.config;

import br.com.pizzariarhino.printer.api.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Lê e grava as {@link Settings} em JSON e avisa quem estiver ouvindo quando mudam.
 */
public class SettingsStore {

    private static final Logger log = LoggerFactory.getLogger(SettingsStore.class);

    private final Path file;
    private final List<Consumer<Settings>> listeners = new CopyOnWriteArrayList<>();
    private volatile Settings current;

    public SettingsStore(Path file) {
        this.file = file;
        this.current = load();
    }

    private Settings load() {
        if (!Files.exists(file)) return new Settings();
        try {
            return Json.mapper().readValue(file.toFile(), Settings.class);
        } catch (IOException e) {
            log.warn("settings.json ilegível; usando o padrão", e);
            return new Settings();
        }
    }

    /** Configuração ativa (não altere: use {@link #update}). */
    public Settings get() {
        return current;
    }

    /** Aplica uma alteração, grava no disco e avisa os ouvintes. */
    public synchronized void update(Consumer<Settings> change) {
        Settings next = current.copy();
        change.accept(next);
        replace(next);
    }

    /** Substitui a configuração inteira (vinda de uma tela), grava e avisa os ouvintes. */
    public synchronized void replace(Settings settings) {
        Settings next = settings.copy();
        save(next);
        current = next;
        listeners.forEach(l -> l.accept(next));
    }

    private void save(Settings s) {
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Json.mapper().writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), s);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.error("Falha ao gravar settings.json", e);
        }
    }

    /** Recebe a configuração nova a cada mudança. */
    public void onChange(Consumer<Settings> listener) {
        listeners.add(listener);
    }
}
