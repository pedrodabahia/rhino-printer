package br.com.pizzariarhino.printer.printing.transports;

import br.com.pizzariarhino.printer.printing.PrintDocument;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * "Impressora de mentira" para desenvolvimento: grava a comanda em {@code .txt} (UTF-8) e os bytes ESC/POS em {@code .bin}.
 * Para simular impressora desligada, crie o arquivo {@code OFFLINE} na pasta de saída.
 */
public class FileTransport implements PrintTransport {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private final Path dir;

    public FileTransport(Path dir) {
        this.dir = dir;
    }

    @Override
    public void send(PrintDocument doc) throws PrintFailedException {
        try {
            Files.createDirectories(dir);
            if (Files.exists(dir.resolve("OFFLINE"))) throw new PrintFailedException("Impressora (arquivo) offline: apague o arquivo OFFLINE");
            String base = STAMP.format(LocalDateTime.now()) + "-" + doc.title().replaceAll("[^A-Za-z0-9#-]+", "_");
            Files.writeString(dir.resolve(base + ".txt"), doc.text(), StandardCharsets.UTF_8);
            Files.write(dir.resolve(base + ".bin"), doc.bytes());
        } catch (IOException e) {
            throw new PrintFailedException("Não foi possível gravar a comanda em arquivo", e);
        }
    }
}
