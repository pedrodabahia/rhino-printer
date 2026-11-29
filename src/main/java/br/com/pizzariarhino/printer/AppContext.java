package br.com.pizzariarhino.printer;

import br.com.pizzariarhino.printer.api.ApiClient;
import br.com.pizzariarhino.printer.api.ApiException;
import br.com.pizzariarhino.printer.api.UnauthorizedException;
import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.api.dto.PrinterIdentity;
import br.com.pizzariarhino.printer.api.sse.PrinterStreamClient;
import br.com.pizzariarhino.printer.api.sse.StreamListener;
import br.com.pizzariarhino.printer.config.AppPaths;
import br.com.pizzariarhino.printer.config.PrintTrigger;
import br.com.pizzariarhino.printer.config.PrinterMode;
import br.com.pizzariarhino.printer.config.SecretStore;
import br.com.pizzariarhino.printer.config.Settings;
import br.com.pizzariarhino.printer.config.SettingsStore;
import br.com.pizzariarhino.printer.config.secret.SecretProtector;
import br.com.pizzariarhino.printer.history.Database;
import br.com.pizzariarhino.printer.history.HistoryRepository;
import br.com.pizzariarhino.printer.history.HistoryService;
import br.com.pizzariarhino.printer.history.RetentionJob;
import br.com.pizzariarhino.printer.jobs.AckQueue;
import br.com.pizzariarhino.printer.jobs.AckRepository;
import br.com.pizzariarhino.printer.jobs.JobProcessor;
import br.com.pizzariarhino.printer.lgpd.AuditLog;
import br.com.pizzariarhino.printer.lgpd.PrivacyService;
import br.com.pizzariarhino.printer.printing.PrinterService;
import br.com.pizzariarhino.printer.status.ConnectionState;
import br.com.pizzariarhino.printer.status.ConnectionStatus;
import br.com.pizzariarhino.printer.status.StatusHub;
import br.com.pizzariarhino.printer.system.AutoStart;
import br.com.pizzariarhino.printer.system.Diagnostics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;

/**
 * Monta e liga todas as peças da aplicação (sem interface). As telas recebem este objeto
 * e usam os serviços expostos pelos getters.
 */
public final class AppContext {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    private final AppPaths paths;
    private final Clock clock = Clock.systemUTC();
    private final StatusHub status = new StatusHub();
    private final SettingsStore settings;
    private final SecretStore secrets;
    private final Database db;
    private final HistoryService history;
    private final AuditLog audit;
    private final PrivacyService privacy;
    private final RetentionJob retention;
    private final ApiClient api;
    private final PrinterService printer;
    private final AckQueue acks;
    private final JobProcessor jobs;
    private final PrinterStreamClient stream;
    private final AutoStart autoStart = new AutoStart();
    private final Diagnostics diagnostics;

    /** O que, se mudar, exige reconectar o stream (vai na URL). */
    private record StreamKey(String apiUrl, int width, boolean ascii) {
        static StreamKey of(Settings s) {
            return new StreamKey(s.apiBase(), s.width, s.codePage.asciiOnly());
        }
    }

    private volatile StreamKey streamKey;

    private AppContext(AppPaths paths) {
        this.paths = paths;
        this.settings = new SettingsStore(paths.settingsFile());
        if (Boolean.getBoolean("rhino.dev") && !settings.get().setupCompleted) {
            settings.update(s -> s.printerMode = PrinterMode.FILE);
        }
        this.secrets = new SecretStore(paths.secretFile(), SecretProtector.forCurrentOs(paths.dataDir()));
        this.db = new Database(paths.database());
        HistoryRepository historyRepo = new HistoryRepository(db);
        this.history = new HistoryService(historyRepo, clock);
        this.audit = new AuditLog(db, clock);
        this.privacy = new PrivacyService(historyRepo, audit, status, clock);
        this.retention = new RetentionJob(historyRepo, settings, audit, status, clock);
        this.api = new ApiClient(() -> settings.get().apiBase(), () -> secrets.key().orElse(""));
        this.printer = new PrinterService(settings, status, paths.ticketsDir());
        this.acks = new AckQueue(new AckRepository(db), historyRepo, api::confirmPrinted, clock);
        this.jobs = new JobProcessor(history, acks, printer::printTicket, settings, status, clock);
        this.stream = new PrinterStreamClient(this::streamParams, new StreamListener() {
            @Override
            public void onPrint(PrintPayload payload) {
                jobs.onPrint(payload);
            }

            @Override
            public void onConnected() {
                jobs.onConnected();
                refreshIdentityAsync();
            }
        }, status);
        this.diagnostics = new Diagnostics(paths);
        this.streamKey = StreamKey.of(settings.get());
        settings.onChange(this::onSettingsChanged);
    }

    /** Cria o contexto (abre banco e configurações). */
    public static AppContext create(AppPaths paths) {
        return new AppContext(paths);
    }

    /** Liga retenção, fila de confirmações, processador e — se houver chave — a conexão. */
    public void start() {
        retention.start();
        acks.start();
        jobs.start();
        connect();
    }

    /** (Re)conecta: valida a chave com /printer/me e abre o stream. */
    public void connect() {
        if (secrets.key().isEmpty()) {
            stream.stop();
            status.publishConnection(ConnectionStatus.of(ConnectionState.NO_KEY));
            return;
        }
        Thread.ofVirtual().name("connect").start(() -> {
            try {
                applyIdentity(api.me());
            } catch (UnauthorizedException e) {
                log.warn("Chave inválida ou desativada (401): aguardando uma nova chave");
                stream.stop();
                status.publishConnection(status.connection().withState(ConnectionState.INVALID_KEY, null));
                return;
            } catch (ApiException e) {
                log.info("Validação da chave adiada: {}", e.getMessage());
            }
            stream.reconnectNow();
        });
    }

    /** Botão "Reconectar agora". */
    public void reconnectNow() {
        connect();
    }

    private void refreshIdentityAsync() {
        Thread.ofVirtual().name("identity").start(() -> {
            try {
                applyIdentity(api.me());
            } catch (ApiException ignored) {
                // o stream já trata a conexão
            }
        });
    }

    /** Mostra loja/impressora e atualiza a cópia local de quando a loja imprime. */
    private void applyIdentity(PrinterIdentity me) {
        status.publishConnection(status.connection().withIdentity(me.store().name(), me.printer().name()));
        PrintTrigger remote = me.printTrigger();
        if (remote != null && remote != settings.get().printTrigger) {
            settings.update(s -> s.printTrigger = remote);
        }
    }

    /**
     * Muda, na API, quando a loja imprime sozinha (ao aceitar ou ao chegar) e guarda a cópia local.
     * Bloqueia: chame fora da thread da tela.
     */
    public void changePrintTrigger(PrintTrigger trigger) throws ApiException {
        PrinterIdentity me = api.updatePrintTrigger(trigger);
        PrintTrigger saved = me.printTrigger() == null ? trigger : me.printTrigger();
        settings.update(s -> s.printTrigger = saved);
        log.info("Impressão automática agora: {}", saved.name());
    }

    /** Salva uma chave nova e reconecta. */
    public void changeKey(String newKey) throws IOException {
        secrets.save(newKey);
        log.info("Chave da impressora atualizada");
        connect();
    }

    private PrinterStreamClient.StreamParams streamParams() {
        Settings s = settings.get();
        return new PrinterStreamClient.StreamParams(s.apiBase(), secrets.key().orElse(""), s.width, s.codePage.asciiOnly());
    }

    private void onSettingsChanged(Settings s) {
        StreamKey next = StreamKey.of(s);
        if (!Objects.equals(next, streamKey)) {
            streamKey = next;
            log.info("Endereço, largura ou página de código mudou: reconectando");
            connect();
        }
    }

    /** Encerramento limpo: fecha o stream, termina a impressão em andamento e grava a fila de confirmações. */
    public void shutdown() {
        log.info("Encerrando");
        stream.shutdown();
        jobs.shutdown();
        acks.shutdown();
        retention.stop();
        db.close();
    }

    public AppPaths paths() {
        return paths;
    }

    public StatusHub status() {
        return status;
    }

    public SettingsStore settings() {
        return settings;
    }

    public SecretStore secrets() {
        return secrets;
    }

    public HistoryService history() {
        return history;
    }

    public PrivacyService privacy() {
        return privacy;
    }

    public RetentionJob retention() {
        return retention;
    }

    public ApiClient api() {
        return api;
    }

    public PrinterService printer() {
        return printer;
    }

    public AckQueue acks() {
        return acks;
    }

    public JobProcessor jobs() {
        return jobs;
    }

    public AutoStart autoStart() {
        return autoStart;
    }

    public Diagnostics diagnostics() {
        return diagnostics;
    }
}
