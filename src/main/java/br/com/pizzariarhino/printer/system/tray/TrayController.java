package br.com.pizzariarhino.printer.system.tray;

import br.com.pizzariarhino.printer.status.ConnectionStatus;
import br.com.pizzariarhino.printer.status.PrinterHealth;
import br.com.pizzariarhino.printer.status.StatusHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.AWTException;
import java.awt.EventQueue;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Ícone na bandeja do Windows (AWT, pois o JavaFX não tem): cor por status e menu
 * Abrir painel, Pausar/Retomar impressão, Página de teste, Sair. Mostra as notificações de falha.
 */
public class TrayController implements StatusHub.Listener {

    private static final Logger log = LoggerFactory.getLogger(TrayController.class);

    private final TrayActions actions;
    private final StatusHub status;
    private TrayIcon icon;
    private MenuItem pauseItem;
    private volatile boolean paused;

    public TrayController(TrayActions actions, StatusHub status, boolean paused) {
        this.actions = actions;
        this.status = status;
        this.paused = paused;
    }

    /** Instala o ícone. {@code false} se o sistema não tem bandeja. */
    public boolean install() {
        if (!SystemTray.isSupported()) {
            log.info("Bandeja do sistema não disponível");
            return false;
        }
        try {
            EventQueue.invokeAndWait(this::create);
        } catch (Exception e) {
            log.warn("Não foi possível criar o ícone da bandeja", e);
            return false;
        }
        status.addListener(this);
        return icon != null;
    }

    private void create() {
        PopupMenu menu = new PopupMenu();
        MenuItem open = new MenuItem("Abrir painel");
        open.addActionListener(e -> actions.openDashboard());
        pauseItem = new MenuItem(pauseLabel());
        pauseItem.addActionListener(e -> actions.togglePause());
        MenuItem test = new MenuItem("Página de teste");
        test.addActionListener(e -> actions.printTestPage());
        MenuItem exit = new MenuItem("Sair");
        exit.addActionListener(e -> actions.requestExit());
        menu.add(open);
        menu.add(pauseItem);
        menu.add(test);
        menu.addSeparator();
        menu.add(exit);

        int size = SystemTray.getSystemTray().getTrayIconSize().width;
        icon = new TrayIcon(TrayIcons.draw(TrayIcons.colorFor(status.connection().state(), true), Math.max(16, size)),
                "Rhino Printer", menu);
        icon.setImageAutoSize(true);
        icon.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() >= 1) actions.openDashboard();
            }
        });
        try {
            SystemTray.getSystemTray().add(icon);
        } catch (AWTException e) {
            icon = null;
            log.warn("Bandeja recusou o ícone", e);
        }
    }

    private String pauseLabel() {
        return paused ? "Retomar impressão" : "Pausar impressão";
    }

    private void refresh() {
        if (icon == null) return;
        EventQueue.invokeLater(() -> {
            ConnectionStatus c = status.connection();
            PrinterHealth p = status.printer();
            int size = SystemTray.getSystemTray().getTrayIconSize().width;
            icon.setImage(TrayIcons.draw(TrayIcons.colorFor(c.state(), p.ok()), Math.max(16, size)));
            String store = c.storeName() == null ? "" : " · " + c.storeName();
            String text = "Rhino Printer" + store + "\n" + c.state().label() + (p.ok() ? "" : "\nImpressora: " + p.message())
                    + (paused ? "\nImpressão pausada" : "");
            icon.setToolTip(text.length() > 120 ? text.substring(0, 120) : text);
            pauseItem.setLabel(pauseLabel());
        });
    }

    @Override
    public void connectionChanged(ConnectionStatus s) {
        refresh();
        if (s.state() == br.com.pizzariarhino.printer.status.ConnectionState.INVALID_KEY) {
            notify("Rhino Printer", "Chave inválida ou desativada. Abra o painel e informe uma nova chave.", TrayIcon.MessageType.ERROR);
        }
    }

    @Override
    public void printerChanged(PrinterHealth health) {
        refresh();
    }

    @Override
    public void pausedChanged(boolean p) {
        paused = p;
        refresh();
    }

    @Override
    public void alert(String title, String message) {
        notify(title, message, TrayIcon.MessageType.WARNING);
    }

    private void notify(String title, String message, TrayIcon.MessageType type) {
        if (icon != null) EventQueue.invokeLater(() -> icon.displayMessage(title, message, type));
    }

    /** Remove o ícone (ao sair). */
    public void uninstall() {
        if (icon != null) {
            TrayIcon i = icon;
            icon = null;
            EventQueue.invokeLater(() -> SystemTray.getSystemTray().remove(i));
        }
    }
}
