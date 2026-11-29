package br.com.pizzariarhino.printer.printing.transports;

import br.com.pizzariarhino.printer.printing.PrintDocument;

import javax.print.DocFlavor;
import javax.print.DocPrintJob;
import javax.print.PrintException;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.print.SimpleDoc;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.PrintRequestAttributeSet;
import javax.print.attribute.standard.JobName;
import javax.print.attribute.standard.PrinterIsAcceptingJobs;
import javax.print.attribute.standard.PrinterState;
import javax.print.attribute.standard.PrinterStateReason;
import javax.print.attribute.standard.PrinterStateReasons;
import javax.print.event.PrintJobAdapter;
import javax.print.event.PrintJobEvent;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Impressora instalada no Windows: envia os bytes crus pelo spooler ({@code DocFlavor.BYTE_ARRAY.AUTOSENSE}).
 * Antes de enviar confere se o Windows diz que a impressora está aceitando trabalhos (offline/erro/sem papel).
 */
public class WindowsPrinterTransport implements PrintTransport {

    private static final DocFlavor FLAVOR = DocFlavor.BYTE_ARRAY.AUTOSENSE;
    private final String printerName;

    public WindowsPrinterTransport(String printerName) {
        this.printerName = printerName;
    }

    /** Nomes das impressoras do Windows, em ordem alfabética. */
    public static List<String> listPrinters() {
        return Arrays.stream(PrintServiceLookup.lookupPrintServices(null, null))
                .map(PrintService::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    @Override
    public void send(PrintDocument doc) throws PrintFailedException {
        PrintService service = find();
        checkReady(service);

        DocPrintJob job = service.createPrintJob();
        CompletableFuture<String> done = new CompletableFuture<>();
        job.addPrintJobListener(new PrintJobAdapter() {
            @Override
            public void printJobCompleted(PrintJobEvent e) {
                done.complete(null);
            }

            @Override
            public void printJobNoMoreEvents(PrintJobEvent e) {
                done.complete(null);
            }

            @Override
            public void printDataTransferCompleted(PrintJobEvent e) {
                done.complete(null);
            }

            @Override
            public void printJobFailed(PrintJobEvent e) {
                done.complete("A impressora recusou o trabalho");
            }

            @Override
            public void printJobCanceled(PrintJobEvent e) {
                done.complete("Impressão cancelada no Windows");
            }
        });

        PrintRequestAttributeSet attrs = new HashPrintRequestAttributeSet();
        attrs.add(new JobName(doc.title(), Locale.getDefault()));
        try {
            job.print(new SimpleDoc(doc.bytes(), FLAVOR, null), attrs);
        } catch (PrintException e) {
            throw new PrintFailedException("Erro ao enviar para a impressora: " + e.getMessage(), e);
        }
        try {
            String error = done.get(20, TimeUnit.SECONDS);
            if (error != null) throw new PrintFailedException(error);
        } catch (TimeoutException e) {
            // o spooler aceitou e não mandou mais eventos: considera enviado
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PrintFailedException("Impressão interrompida");
        } catch (java.util.concurrent.ExecutionException e) {
            throw new PrintFailedException("Erro ao enviar para a impressora", e);
        }
    }

    private PrintService find() throws PrintFailedException {
        if (printerName == null || printerName.isBlank()) {
            throw new PrintFailedException("Nenhuma impressora escolhida nas configurações");
        }
        for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) {
            if (s.getName().equalsIgnoreCase(printerName)) return s;
        }
        throw new PrintFailedException("Impressora \"" + printerName + "\" não encontrada no Windows");
    }

    private static void checkReady(PrintService s) throws PrintFailedException {
        PrinterStateReasons reasons = s.getAttribute(PrinterStateReasons.class);
        if (reasons != null) {
            if (reasons.containsKey(PrinterStateReason.MEDIA_EMPTY) || reasons.containsKey(PrinterStateReason.MEDIA_NEEDED)) {
                throw new PrintFailedException("Impressora sem papel");
            }
            if (reasons.containsKey(PrinterStateReason.DOOR_OPEN) || reasons.containsKey(PrinterStateReason.COVER_OPEN)) {
                throw new PrintFailedException("Tampa da impressora aberta");
            }
        }
        PrinterIsAcceptingJobs accepting = s.getAttribute(PrinterIsAcceptingJobs.class);
        if (accepting == PrinterIsAcceptingJobs.NOT_ACCEPTING_JOBS) {
            throw new PrintFailedException("Impressora desligada, offline ou com erro");
        }
        PrinterState state = s.getAttribute(PrinterState.class);
        if (state == PrinterState.STOPPED) {
            throw new PrintFailedException("Impressora parada (verifique no Windows)");
        }
    }
}
