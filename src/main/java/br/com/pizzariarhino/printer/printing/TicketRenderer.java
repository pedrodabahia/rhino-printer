package br.com.pizzariarhino.printer.printing;

import br.com.pizzariarhino.printer.config.CutMode;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Transforma a comanda em texto (o {@code ticket} da API) nos bytes ESC/POS:
 * inicializa, escolhe a página de código, destaca "PEDIDO #N" (negrito, tamanho duplo, centralizado),
 * avança as linhas, corta e repete para cada via. A gaveta/bipe só acontecem na primeira via.
 */
public class TicketRenderer {

    private static final Pattern ORDER_LINE = Pattern.compile("^\\s*PEDIDO #(\\d+)\\s*$");

    /** Monta todas as vias de uma comanda. */
    public byte[] render(String ticket, PrintOptions opt) {
        EscPosBuilder b = new EscPosBuilder(opt.codePage().charset());
        String[] lines = normalize(ticket).split("\n", -1);
        for (int copy = 0; copy < opt.copies(); copy++) {
            b.initialize().codeTable(opt.codePage().escPosTable());
            if (copy == 0 && opt.beep()) b.beep(2, 3);
            if (copy == 0 && opt.openDrawer()) b.openDrawer();
            for (String line : lines) writeLine(b, line, opt.highlightOrderNumber());
            b.feed(opt.feedLines());
            cut(b, opt.cutMode());
        }
        return b.build();
    }

    private static void writeLine(EscPosBuilder b, String line, boolean highlight) {
        Matcher m = highlight ? ORDER_LINE.matcher(line) : null;
        if (m != null && m.matches()) {
            // tamanho duplo ocupa 2 colunas por letra: centraliza pela impressora, não por espaços
            b.align(1).bold(true).size(2, 2).line("PEDIDO #" + m.group(1)).size(1, 1).bold(false).align(0);
        } else {
            b.line(line);
        }
    }

    private static void cut(EscPosBuilder b, CutMode mode) {
        switch (mode) {
            case FULL -> b.fullCut();
            case PARTIAL -> b.partialCut();
            case NONE -> {
                // sem corte: só o avanço
            }
        }
    }

    /** \r\n → \n e tira a linha vazia final duplicada (a comanda já termina com \n). */
    static String normalize(String ticket) {
        String t = ticket == null ? "" : ticket.replace("\r\n", "\n");
        while (t.endsWith("\n")) t = t.substring(0, t.length() - 1);
        return t;
    }
}
