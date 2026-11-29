package br.com.pizzariarhino.printer.ui.components.printer;

import br.com.pizzariarhino.printer.config.CodePage;
import br.com.pizzariarhino.printer.config.PrinterMode;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Forms;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Escolha da impressora (Windows, rede ou arquivo), largura da bobina e página de código.
 * Usado no assistente e na tela de configurações.
 */
public class PrinterForm extends VBox {

    /** Opção de largura: rótulo + colunas. */
    public record WidthOption(String label, int columns) {
        @Override
        public String toString() {
            return label;
        }
    }

    public static final List<WidthOption> WIDTHS = List.of(
            new WidthOption("80 mm (48 colunas)", 48),
            new WidthOption("58 mm (32 colunas)", 32));

    private final ComboBox<PrinterMode> mode = new ComboBox<>(FXCollections.observableArrayList(PrinterMode.values()));
    private final ComboBox<String> windowsPrinter = new ComboBox<>();
    private final TextField host = new TextField();
    private final Spinner<Integer> port = new Spinner<>(1, 65535, 9100);
    private final ComboBox<WidthOption> width = new ComboBox<>(FXCollections.observableArrayList(WIDTHS));
    private final ComboBox<CodePage> codePage = new ComboBox<>(FXCollections.observableArrayList(CodePage.values()));
    private final HBox windowsRow;
    private final HBox networkRow;

    public PrinterForm(List<String> windowsPrinters) {
        super(10);
        windowsPrinter.setItems(FXCollections.observableArrayList(windowsPrinters));
        windowsPrinter.setPromptText(windowsPrinters.isEmpty() ? "Nenhuma impressora instalada" : "Escolha…");
        windowsPrinter.setMaxWidth(Double.MAX_VALUE);
        host.setPromptText("ex.: 192.168.0.50");
        port.setEditable(true);
        port.setPrefWidth(110);

        windowsRow = new HBox(8, windowsPrinter);
        networkRow = new HBox(8, host, port);
        GridPane g = Forms.grid();
        Forms.row(g, "Tipo", mode);
        Forms.row(g, "Impressora", new VBox(windowsRow, networkRow));
        Forms.row(g, "Largura da bobina", width);
        Forms.row(g, "Página de código", codePage);
        getChildren().addAll(g, Forms.hint("Se os acentos saírem errados, troque a página de código (CP850 ou CP860) "
                + "ou use ASCII (sem acentos)."));
        mode.valueProperty().addListener((o, a, m) -> toggleRows(m));
    }

    private void toggleRows(PrinterMode m) {
        boolean win = m == PrinterMode.WINDOWS;
        boolean net = m == PrinterMode.NETWORK;
        windowsRow.setVisible(win);
        windowsRow.setManaged(win);
        networkRow.setVisible(net);
        networkRow.setManaged(net);
    }

    /** Preenche com a configuração. */
    public void load(Settings s) {
        mode.setValue(s.printerMode);
        windowsPrinter.setValue(s.windowsPrinterName);
        if (s.windowsPrinterName == null && !windowsPrinter.getItems().isEmpty()) {
            windowsPrinter.getItems().stream().filter(n -> n.toLowerCase().matches(".*(pos|termic|thermal|80|58|epson|elgin|bematech|daruma).*"))
                    .findFirst().ifPresent(windowsPrinter::setValue);
        }
        host.setText(s.networkHost);
        port.getValueFactory().setValue(s.networkPort);
        width.setValue(WIDTHS.stream().filter(w -> w.columns() == s.width).findFirst().orElse(WIDTHS.getFirst()));
        codePage.setValue(s.codePage);
        toggleRows(s.printerMode);
    }

    /** Copia o que está na tela para {@code s}. */
    public void applyTo(Settings s) {
        s.printerMode = mode.getValue();
        s.windowsPrinterName = windowsPrinter.getValue();
        s.networkHost = host.getText() == null ? null : host.getText().trim();
        s.networkPort = port.getValue();
        s.width = width.getValue().columns();
        s.codePage = codePage.getValue();
    }

    /** Mensagem de erro se faltar algo; nulo se estiver tudo certo. */
    public String validate() {
        if (mode.getValue() == PrinterMode.WINDOWS && windowsPrinter.getValue() == null) return "Escolha a impressora do Windows.";
        if (mode.getValue() == PrinterMode.NETWORK && (host.getText() == null || host.getText().isBlank())) {
            return "Informe o IP da impressora de rede.";
        }
        return null;
    }
}
