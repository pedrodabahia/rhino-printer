package br.com.pizzariarhino.printer.system;

/** Pequenas perguntas sobre o sistema operacional. */
public final class OsInfo {

    private OsInfo() {
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /** Caminho do .exe instalado pelo jpackage; nulo ao rodar pelo IntelliJ/Gradle. */
    public static String installedExe() {
        return System.getProperty("jpackage.app-path");
    }

    /** Versão da aplicação (do jpackage ou do manifesto do jar). */
    public static String appVersion() {
        String v = System.getProperty("jpackage.app-version");
        if (v != null) return v;
        Package p = OsInfo.class.getPackage();
        return p != null && p.getImplementationVersion() != null ? p.getImplementationVersion() : "dev";
    }
}
