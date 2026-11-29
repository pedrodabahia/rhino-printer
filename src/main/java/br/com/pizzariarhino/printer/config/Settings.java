package br.com.pizzariarhino.printer.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Configurações da aplicação, gravadas em JSON em {@code %APPDATA%\RhinoPrinter\settings.json}.
 * A chave da impressora NÃO fica aqui: ela vai criptografada para o {@link SecretStore}.
 * Campos públicos e mutáveis, para o Jackson e as telas; use {@link #copy()} antes de editar.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Settings {

    public static final String DEFAULT_API_URL = "http://localhost:4000/api";

    // conexão
    public String apiUrl = DEFAULT_API_URL;
    public boolean startWithWindows = true;
    public boolean startMinimized = false;

    // impressora
    public PrinterMode printerMode = PrinterMode.WINDOWS;
    public String windowsPrinterName;
    public String networkHost;
    public int networkPort = 9100;
    /** Colunas da comanda: 48 = bobina 80 mm, 32 = 58 mm. Vai no {@code width} da URL. */
    public int width = 48;
    public CodePage codePage = CodePage.CP850;
    public int copies = 1;
    public int feedLines = 4;
    public CutMode cutMode = CutMode.PARTIAL;
    public boolean highlightOrderNumber = true;
    public boolean autoPrint = true;
    /** Cópia local de quando a loja imprime (a fonte é a API; atualizada a cada /printer/me). */
    public PrintTrigger printTrigger = PrintTrigger.ON_ACCEPT;
    public boolean openDrawer = false;
    public boolean beep = false;

    // LGPD
    public boolean privacyAccepted = false;
    /** Dias com a comanda completa (1, 7, 15 ou 30). Depois o registro é anonimizado. */
    public int fullRetentionDays = 7;
    /** Dias que o registro anonimizado fica guardado antes de ser apagado. */
    public int anonymizedRetentionDays = 90;

    // controle
    public boolean setupCompleted = false;

    /** Cópia independente, para editar numa tela sem mexer na configuração ativa. */
    public Settings copy() {
        Settings s = new Settings();
        s.apiUrl = apiUrl;
        s.startWithWindows = startWithWindows;
        s.startMinimized = startMinimized;
        s.printerMode = printerMode;
        s.windowsPrinterName = windowsPrinterName;
        s.networkHost = networkHost;
        s.networkPort = networkPort;
        s.width = width;
        s.codePage = codePage;
        s.copies = copies;
        s.feedLines = feedLines;
        s.cutMode = cutMode;
        s.highlightOrderNumber = highlightOrderNumber;
        s.autoPrint = autoPrint;
        s.printTrigger = printTrigger;
        s.openDrawer = openDrawer;
        s.beep = beep;
        s.privacyAccepted = privacyAccepted;
        s.fullRetentionDays = fullRetentionDays;
        s.anonymizedRetentionDays = anonymizedRetentionDays;
        s.setupCompleted = setupCompleted;
        return s;
    }

    /** Endereço da API sem a barra final. */
    public String apiBase() {
        String url = apiUrl == null || apiUrl.isBlank() ? DEFAULT_API_URL : apiUrl.trim();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
