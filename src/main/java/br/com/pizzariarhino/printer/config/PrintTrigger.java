package br.com.pizzariarhino.printer.config;

/**
 * Quando a loja imprime sozinha. A escolha fica guardada na API (vale para a loja da chave),
 * porque é a API que decide em que momento cria o trabalho de impressão.
 */
public enum PrintTrigger {
    /** Imprime quando alguém aceita o pedido no painel (sai de "Novo"). Padrão. */
    ON_ACCEPT("Quando o pedido for aceito no painel"),
    /** Imprime assim que o pedido chega, sem esperar o aceite. */
    ON_RECEIVE("Assim que o pedido chegar (sem esperar o aceite)");

    private final String label;

    PrintTrigger(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
