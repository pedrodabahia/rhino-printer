package br.com.pizzariarhino.printer.printing;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Texto da página de teste: acentos, réguas de 32 e 48 colunas e um pedido de exemplo
 * no mesmo layout da API (para conferir largura, página de código e corte).
 */
public final class TestPage {

    private TestPage() {
    }

    /** Página de teste para a largura configurada. {@code ascii} tira os acentos. */
    public static String build(int width, boolean ascii) {
        String when = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        StringBuilder sb = new StringBuilder();
        sb.append("=".repeat(width)).append('\n');
        sb.append(center("PIZZARIA RHINO", width)).append('\n');
        sb.append(center("PÁGINA DE TESTE", width)).append('\n');
        sb.append(center(when, width)).append('\n');
        sb.append("-".repeat(width)).append('\n');
        sb.append("Acentos: áàâãä éêë íï óôõö úü ç").append('\n');
        sb.append("         ÁÀÂÃ ÉÊ Í ÓÔÕ Ú Ç ª º").append('\n');
        sb.append("Símbolos: R$ 12,50 · nº 10 · 1/2").append('\n');
        sb.append("-".repeat(width)).append('\n');
        sb.append("Régua 32 colunas:").append('\n').append(ruler(32)).append('\n');
        sb.append("Régua 48 colunas:").append('\n').append(ruler(48)).append('\n');
        sb.append("(a régua da sua bobina deve caber numa linha só)").append('\n');
        sb.append("=".repeat(width)).append('\n');
        sb.append(sampleOrder(width));
        String text = sb.toString();
        return ascii ? stripAccents(text) : text;
    }

    private static String sampleOrder(int w) {
        StringBuilder sb = new StringBuilder();
        sb.append(center("PEDIDO #123", w)).append('\n');
        sb.append(center("EXEMPLO · SITE", w)).append('\n');
        sb.append("-".repeat(w)).append('\n');
        sb.append("ENTREGA").append('\n');
        sb.append("Cliente: João da Silva").append('\n');
        sb.append("Rua das Araucárias, 100 - ap 2").append('\n');
        sb.append("Pagamento: PIX").append('\n');
        sb.append("-".repeat(w)).append('\n');
        sb.append(leftRight("1x Pizza Grande: Calabresa", "R$ 76,00", w)).append('\n');
        sb.append("   Borda Catupiry").append('\n');
        sb.append(leftRight("2x Refrigerante 2L", "R$ 24,00", w)).append('\n');
        sb.append("-".repeat(w)).append('\n');
        sb.append(leftRight("TOTAL", "R$ 100,00", w)).append('\n');
        sb.append("-".repeat(w)).append('\n');
        sb.append("OBS: sem cebola, troco para 100").append('\n');
        sb.append("=".repeat(w)).append('\n');
        return sb.toString();
    }

    /** "1234567890" repetido até n colunas, terminando com '|'. */
    static String ruler(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < n; i++) sb.append(i % 10);
        return sb.append('|').toString();
    }

    private static String center(String s, int w) {
        if (s.length() >= w) return s;
        return " ".repeat((w - s.length()) / 2) + s;
    }

    private static String leftRight(String left, String right, int w) {
        int gap = w - left.length() - right.length();
        if (gap < 1) return left + "\n" + " ".repeat(Math.max(0, w - right.length())) + right;
        return left + " ".repeat(gap) + right;
    }

    /** "Cartão · nº" → "Cartao - no" (para a página de código ASCII). */
    public static String stripAccents(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replace('·', '-').replace('º', 'o').replace('ª', 'a').replaceAll("[^\\x20-\\x7e\\n]", "?");
    }
}
