package br.com.pizzariarhino.printer.system;

import br.com.pizzariarhino.printer.api.Json;
import br.com.pizzariarhino.printer.config.AppPaths;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.status.StatusHub;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * "Exportar diagnóstico": um .zip com os logs, a configuração e um resumo do estado,
 * para o suporte. Não inclui a chave (ela nem fica nas configurações) nem o banco com dados de clientes.
 */
public class Diagnostics {

    private final AppPaths paths;

    public Diagnostics(AppPaths paths) {
        this.paths = paths;
    }

    /** Gera o zip em {@code target}. */
    public void export(Path target, Settings settings, StatusHub status, int pendingAcks) throws IOException {
        try (OutputStream fos = Files.newOutputStream(target); ZipOutputStream zip = new ZipOutputStream(fos)) {
            ObjectNode summary = Json.mapper().createObjectNode();
            summary.put("versao", OsInfo.appVersion());
            summary.put("java", System.getProperty("java.version"));
            summary.put("sistema", System.getProperty("os.name") + " " + System.getProperty("os.version"));
            summary.put("conexao", status.connection().state().name());
            summary.put("loja", status.connection().storeName());
            summary.put("impressora", status.printer().message());
            summary.put("confirmacoesPendentes", pendingAcks);
            put(zip, "resumo.json", Json.mapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(summary));
            // Settings não tem a chave nem dados de clientes
            put(zip, "settings.json", Json.mapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(settings));
            if (Files.isDirectory(paths.logsDir())) {
                try (Stream<Path> logs = Files.list(paths.logsDir())) {
                    for (Path p : logs.filter(Files::isRegularFile).toList()) {
                        put(zip, "logs/" + p.getFileName(), Files.readAllBytes(p));
                    }
                }
            }
            put(zip, "LEIA-ME.txt", ("Diagnóstico do Rhino Printer. Não contém a chave da impressora nem o histórico de pedidos.\n")
                    .getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }
}
