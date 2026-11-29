package br.com.pizzariarhino.printer.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Onde a aplicação guarda tudo: {@code %APPDATA%\RhinoPrinter} no Windows.
 * Em outros sistemas (desenvolvimento) usa {@code ~/.rhino-printer}. A propriedade
 * {@code -Drhino.dataDir=...} troca a pasta (usada por {@code ./gradlew run -Pdev}).
 */
public record AppPaths(Path dataDir) {

    /** Descobre a pasta de dados e cria as subpastas. */
    public static AppPaths resolve() {
        String override = System.getProperty("rhino.dataDir");
        Path dir;
        if (override != null && !override.isBlank()) {
            dir = Path.of(override);
        } else if (System.getenv("APPDATA") != null) {
            dir = Path.of(System.getenv("APPDATA"), "RhinoPrinter");
        } else {
            dir = Path.of(System.getProperty("user.home"), ".rhino-printer");
        }
        AppPaths paths = new AppPaths(dir.toAbsolutePath());
        paths.createDirs();
        return paths;
    }

    private void createDirs() {
        try {
            Files.createDirectories(logsDir());
            Files.createDirectories(ticketsDir());
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta de dados " + dataDir, e);
        }
    }

    /** Banco SQLite do histórico. */
    public Path database() {
        return dataDir.resolve("rhino-printer.db");
    }

    /** Configurações (sem a chave). */
    public Path settingsFile() {
        return dataDir.resolve("settings.json");
    }

    /** Chave da impressora, criptografada. */
    public Path secretFile() {
        return dataDir.resolve("printer-key.bin");
    }

    /** Logs rotativos. */
    public Path logsDir() {
        return dataDir.resolve("logs");
    }

    /** Saída do "transporte de arquivo" (comandas em .txt, para testar sem impressora). */
    public Path ticketsDir() {
        return dataDir.resolve("comandas-txt");
    }

    /** Texto do aviso de privacidade editado pela loja (opcional; substitui o padrão). */
    public Path privacyNoticeOverride() {
        return dataDir.resolve("aviso-privacidade.txt");
    }
}
