package br.com.pizzariarhino.printer.printing;

/**
 * O que vai para um transporte.
 *
 * @param title nome do trabalho no spooler do Windows ("Pedido #12") — sem dados do cliente
 * @param bytes ESC/POS prontos
 * @param text  a comanda em texto (usada pelo transporte de arquivo)
 */
public record PrintDocument(String title, byte[] bytes, String text) {
}
