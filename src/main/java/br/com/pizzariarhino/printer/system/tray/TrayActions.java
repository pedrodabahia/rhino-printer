package br.com.pizzariarhino.printer.system.tray;

/** O que o menu da bandeja pede para a aplicação fazer. */
public interface TrayActions {

    void openDashboard();

    void togglePause();

    void printTestPage();

    /** "Sair": a aplicação pergunta se tem certeza. */
    void requestExit();
}
