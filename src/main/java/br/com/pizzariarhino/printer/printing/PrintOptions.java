package br.com.pizzariarhino.printer.printing;

import br.com.pizzariarhino.printer.config.CodePage;
import br.com.pizzariarhino.printer.config.CutMode;
import br.com.pizzariarhino.printer.config.Settings;

/** O que muda na montagem dos bytes, tirado das {@link Settings}. */
public record PrintOptions(CodePage codePage, int copies, int feedLines, CutMode cutMode,
                           boolean highlightOrderNumber, boolean openDrawer, boolean beep) {

    public static PrintOptions from(Settings s) {
        return new PrintOptions(s.codePage, Math.max(1, Math.min(3, s.copies)), Math.max(0, s.feedLines),
                s.cutMode, s.highlightOrderNumber, s.openDrawer, s.beep);
    }

    /** Mesmas opções com outro número de vias (a página de teste sai em uma). */
    public PrintOptions withCopies(int n) {
        return new PrintOptions(codePage, n, feedLines, cutMode, highlightOrderNumber, openDrawer, beep);
    }
}
