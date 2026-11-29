package br.com.pizzariarhino.printer.printing;

import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.config.SettingsStore;
import br.com.pizzariarhino.printer.printing.transports.FileTransport;
import br.com.pizzariarhino.printer.printing.transports.NetworkTransport;
import br.com.pizzariarhino.printer.printing.transports.PrintFailedException;
import br.com.pizzariarhino.printer.printing.transports.PrintTransport;
import br.com.pizzariarhino.printer.printing.transports.WindowsPrinterTransport;
import br.com.pizzariarhino.printer.status.PrinterHealth;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

/**
 * Fachada da impressão: escolhe o transporte conforme a configuração, monta os bytes e envia.
 * Uma impressão por vez ({@code synchronized}) e publica o estado da impressora no {@link StatusHub}.
 */
public class PrinterService {

    private static final Logger log = LoggerFactory.getLogger(PrinterService.class);

    private final SettingsStore settings;
    private final StatusHub status;
    private final Path fileOutputDir;
    private final TicketRenderer renderer = new TicketRenderer();

    public PrinterService(SettingsStore settings, StatusHub status, Path fileOutputDir) {
        this.settings = settings;
        this.status = status;
        this.fileOutputDir = fileOutputDir;
    }

    /** Imprime uma comanda com as opções atuais. Lança exceção com o motivo se der errado. */
    public void printTicket(String title, String ticket) throws PrintFailedException {
        Settings s = settings.get();
        send(s, new PrintDocument(title, renderer.render(ticket, PrintOptions.from(s)), ticket));
    }

    /** Página de teste com a configuração informada (pode ser uma ainda não salva, do assistente). */
    public void printTestPage(Settings s) throws PrintFailedException {
        String text = TestPage.build(s.width, s.codePage.asciiOnly());
        byte[] bytes = renderer.render(text, PrintOptions.from(s).withCopies(1));
        send(s, new PrintDocument("Rhino Printer - teste", bytes, text));
    }

    private synchronized void send(Settings s, PrintDocument doc) throws PrintFailedException {
        try {
            transportFor(s).send(doc);
            status.publishPrinter(PrinterHealth.ready());
        } catch (PrintFailedException e) {
            log.warn("Falha na impressão ({}): {}", doc.title(), e.getMessage());
            status.publishPrinter(PrinterHealth.error(e.getMessage()));
            throw e;
        } catch (RuntimeException e) {
            log.error("Erro inesperado na impressão ({})", doc.title(), e);
            PrintFailedException pfe = new PrintFailedException("Erro inesperado: " + e.getClass().getSimpleName());
            status.publishPrinter(PrinterHealth.error(pfe.getMessage()));
            throw pfe;
        }
    }

    private PrintTransport transportFor(Settings s) {
        return switch (s.printerMode) {
            case WINDOWS -> new WindowsPrinterTransport(s.windowsPrinterName);
            case NETWORK -> new NetworkTransport(s.networkHost, s.networkPort);
            case FILE -> new FileTransport(fileOutputDir);
        };
    }

    /** Nomes das impressoras instaladas no Windows. */
    public List<String> windowsPrinters() {
        try {
            List<String> names = WindowsPrinterTransport.listPrinters();
            // nomes de impressoras não são dados pessoais: ajudam o suporte a ver o que o Java enxerga
            log.info("Impressoras do sistema encontradas: {} {}", names.size(), names);
            return names;
        } catch (RuntimeException e) {
            log.error("Falha ao listar as impressoras do sistema", e);
            return List.of();
        }
    }

    /** Pasta onde o transporte de arquivo grava as comandas. */
    public Path fileOutputDir() {
        return fileOutputDir;
    }
}
