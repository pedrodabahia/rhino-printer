package br.com.pizzariarhino.printer.printing;

import br.com.pizzariarhino.printer.config.CodePage;
import br.com.pizzariarhino.printer.config.CutMode;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketRendererTest {

    private final TicketRenderer renderer = new TicketRenderer();

    private static PrintOptions opts(CodePage cp, int copies, CutMode cut, boolean highlight) {
        return new PrintOptions(cp, copies, 3, cut, highlight, false, false);
    }

    private static int indexOf(byte[] hay, byte[] needle, int from) {
        outer:
        for (int i = from; i <= hay.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    private static int count(byte[] hay, byte[] needle) {
        int n = 0;
        for (int i = indexOf(hay, needle, 0); i >= 0; i = indexOf(hay, needle, i + 1)) n++;
        return n;
    }

    @Test
    void startsWithInitAndCodeTable() {
        byte[] b = renderer.render("oi\n", opts(CodePage.CP860, 1, CutMode.NONE, false));
        assertArrayEquals(new byte[]{0x1B, '@', 0x1B, 't', 3}, Arrays.copyOf(b, 5));
    }

    @Test
    void encodesAccentsInCp850() {
        byte[] b = renderer.render("Cartão açaí\n", opts(CodePage.CP850, 1, CutMode.NONE, false));
        byte[] expected = "Cartão açaí".getBytes(Charset.forName("IBM850"));
        assertTrue(indexOf(b, expected, 0) > 0);
        assertEquals((byte) 0xC6, "ã".getBytes(Charset.forName("IBM850"))[0]); // ã no CP850
    }

    @Test
    void highlightsOrderNumberWithBoldDoubleSizeCentered() {
        String ticket = "=====\n" + " ".repeat(19) + "PEDIDO #12\n-----\n";
        byte[] b = renderer.render(ticket, opts(CodePage.CP850, 1, CutMode.PARTIAL, true));
        byte[] seq = {0x1B, 'a', 1, 0x1B, 'E', 1, 0x1D, '!', 0x11, 'P', 'E', 'D', 'I', 'D', 'O', ' ', '#', '1', '2', '\n'};
        assertTrue(indexOf(b, seq, 0) > 0, "PEDIDO #12 em destaque, sem os espaços de centralização");
        assertTrue(indexOf(b, new byte[]{0x1D, '!', 0x00}, 0) > 0, "volta ao tamanho normal");
    }

    @Test
    void noHighlightKeepsLineAsIs() {
        byte[] b = renderer.render("  PEDIDO #12\n", opts(CodePage.CP850, 1, CutMode.NONE, false));
        assertEquals(-1, indexOf(b, new byte[]{0x1D, '!'}, 0));
        assertTrue(indexOf(b, "  PEDIDO #12\n".getBytes(), 0) > 0);
    }

    @Test
    void feedsAndCutsOncePerCopy() {
        byte[] b = renderer.render("x\n", opts(CodePage.ASCII, 3, CutMode.FULL, false));
        assertEquals(3, count(b, new byte[]{0x1D, 'V', 0}));
        assertEquals(3, count(b, new byte[]{0x1B, 'd', 3}));
        assertEquals(3, count(b, new byte[]{0x1B, '@'}));
    }

    @Test
    void partialAndNoCut() {
        assertEquals(1, count(renderer.render("x", opts(CodePage.ASCII, 1, CutMode.PARTIAL, false)), new byte[]{0x1D, 'V', 1}));
        assertEquals(0, count(renderer.render("x", opts(CodePage.ASCII, 1, CutMode.NONE, false)), new byte[]{0x1D, 'V'}));
    }

    @Test
    void drawerAndBeepOnlyOnFirstCopy() {
        PrintOptions o = new PrintOptions(CodePage.ASCII, 2, 0, CutMode.NONE, false, true, true);
        byte[] b = renderer.render("x", o);
        assertEquals(1, count(b, new byte[]{0x1B, 'p', 0}));
        assertEquals(1, count(b, new byte[]{0x1B, 'B'}));
    }

    @Test
    void testPageRulersFitWidth() {
        String page = TestPage.build(32, false);
        assertTrue(page.contains("Régua 32"));
        assertEquals(32, TestPage.ruler(32).length());
        assertEquals(48, TestPage.ruler(48).length());
        for (String line : page.split("\n")) {
            if (!line.startsWith("1234")) assertTrue(line.length() <= 48, line);
        }
        assertFalse(TestPage.build(48, true).contains("é"));
    }
}
