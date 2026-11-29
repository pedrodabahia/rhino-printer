package br.com.pizzariarhino.printer.ui.components.printer;

import br.com.pizzariarhino.printer.config.CodePage;
import br.com.pizzariarhino.printer.config.PrinterMode;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.ui.components.Forms;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Supplier;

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

    private final Supplier<List<String>> printerLister;
    private final javafx.scene.control.Label noPrinters = Forms.hint("Nenhuma impressora instalada no Windows. "
            + "Instale o driver da impressora (para Epson: \"EPSON Advanced Printer Driver\" do seu modelo) "
            + "e clique em \"Atualizar lista\".");

    /** @param printerLister lê as impressoras instaladas no Windows (chamado de novo em "Atualizar lista") */
    public PrinterForm(Supplier<List<String>> printerLister) {
        super(10);
        this.printerLister = printerLister;
        windowsPrinter.setMaxWidth(Double.MAX_VALUE);
        Button refresh = new Button("Atualizar lista");
        refresh.setOnAction(e -> refreshPrinters());
        refreshPrinters();
        host.setPromptText("ex.: 192.168.0.50");
        port.setEditable(true);
        port.setPrefWidth(110);

        HBox.setHgrow(windowsPrinter, javafx.scene.layout.Priority.ALWAYS);
        windowsRow = new HBox(8, windowsPrinter, refresh);
        networkRow = new HBox(8, host, port);
        GridPane g = Forms.grid();
        Forms.row(g, "Tipo", mode);
        Forms.row(g, "Impressora", new VBox(6, windowsRow, noPrinters, networkRow));
        Forms.row(g, "Largura da bobina", width);
        Forms.row(g, "Página de código", codePage);
        getChildren().addAll(g, Forms.hint("Se os acentos saírem errados, troque a página de código (CP850 ou CP860) "
                + "ou use ASCII (sem acentos)."));
        mode.valueProperty().addListener((o, a, m) -> toggleRows(m));
    }

    /** Relê as impressoras do Windows (ex.: depois de instalar o driver), mantendo a escolhida se ainda existir. */
    private void refreshPrinters() {
        String current = windowsPrinter.getValue();
        List<String> names = printerLister.get();
        windowsPrinter.setItems(FXCollections.observableArrayList(names));
        windowsPrinter.setPromptText(names.isEmpty() ? "Nenhuma impressora encontrada" : "Escolha a impressora…");
        if (current != null && names.contains(current)) windowsPrinter.setValue(current);
        boolean empty = names.isEmpty() && mode.getValue() == PrinterMode.WINDOWS;
        noPrinters.setVisible(empty);
        noPrinters.setManaged(empty);
    }

    private void toggleRows(PrinterMode m) {
        boolean win = m == PrinterMode.WINDOWS;
        boolean empty = win && windowsPrinter.getItems().isEmpty();
        noPrinters.setVisible(empty);
        noPrinters.setManaged(empty);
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
        if (mode.getValue() == PrinterMode.WINDOWS && windowsPrinter.getValue() == null) {
            return windowsPrinter.getItems().isEmpty()
                    ? "Nenhuma impressora instalada no Windows. Instale o driver da impressora e clique em \"Atualizar lista\"."
                    : "Escolha a impressora na lista.";
        }
        if (mode.getValue() == PrinterMode.NETWORK && (host.getText() == null || host.getText().isBlank())) {
            return "Informe o IP da impressora de rede.";
        }
        return null;
    }
}
