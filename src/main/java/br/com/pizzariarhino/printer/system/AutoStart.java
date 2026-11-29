package br.com.pizzariarhino.printer.system;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Início automático com o Windows: valor "RhinoPrinter" em
 * {@code HKCU\Software\Microsoft\Windows\CurrentVersion\Run} apontando para o .exe com {@code --minimized}.
 * Só funciona na versão instalada (fora dela não há .exe para apontar).
 */
public class AutoStart {

    private static final Logger log = LoggerFactory.getLogger(AutoStart.class);
    private static final String RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String VALUE = "RhinoPrinter";

    /** Se dá para configurar (Windows + aplicação instalada). */
    public boolean isSupported() {
        return OsInfo.isWindows() && OsInfo.installedExe() != null;
    }

    public boolean isEnabled() {
        if (!OsInfo.isWindows()) return false;
        try {
            return Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Liga ou desliga. Devolve {@code false} se não foi possível. */
    public boolean apply(boolean enabled) {
        if (!isSupported()) {
            log.info("Início automático ignorado: aplicação não instalada ou fora do Windows");
            return false;
        }
        try {
            if (enabled) {
                String cmd = "\"" + OsInfo.installedExe() + "\" --minimized";
                Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE, cmd);
            } else if (isEnabled()) {
                Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE);
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("Não foi possível alterar o início automático", e);
            return false;
        }
    }
}
