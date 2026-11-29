package br.com.pizzariarhino.printer.system;

import br.com.pizzariarhino.printer.printing.transports.WindowsPrinterTransport;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import java.util.List;

/**
 * Diagnóstico de linha de comando: lista as impressoras que o Java enxerga, pelo mesmo caminho que a aplicação usa.
 * Usado no GitHub Actions (Windows) e pelo suporte:
 * {@code java -cp "lib/*" br.com.pizzariarhino.printer.system.PrinterCheck}. Sai com código 2 se não achar nenhuma.
 */
public final class PrinterCheck {

    private PrinterCheck() {
    }

    public static void main(String[] args) {
        System.out.println("Java " + System.getProperty("java.version") + " em " + System.getProperty("os.name"));
        List<String> names = WindowsPrinterTransport.listPrinters();
        System.out.println("Impressoras encontradas: " + names.size());
        names.forEach(n -> System.out.println("  - " + n));
        PrintService def = PrintServiceLookup.lookupDefaultPrintService();
        System.out.println("Padrão do sistema: " + (def == null ? "(nenhuma)" : def.getName()));
        if (names.isEmpty()) System.exit(2);
    }
}
