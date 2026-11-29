package br.com.pizzariarhino.printer.printing;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;

/**
 * Monta os bytes ESC/POS crus que vão para a impressora térmica.
 * Cada método escreve um comando e devolve o próprio builder.
 */
public class EscPosBuilder {

    private static final int ESC = 0x1B;
    private static final int GS = 0x1D;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream(2048);
    private final Charset charset;

    public EscPosBuilder(Charset charset) {
        this.charset = charset;
    }

    /** {@code ESC @}: volta a impressora ao estado inicial. */
    public EscPosBuilder initialize() {
        return raw(ESC, '@');
    }

    /** {@code ESC t n}: escolhe a página de código (0 = PC437, 2 = PC850, 3 = PC860). */
    public EscPosBuilder codeTable(int n) {
        return raw(ESC, 't', n);
    }

    /** {@code ESC E n}: negrito liga/desliga. */
    public EscPosBuilder bold(boolean on) {
        return raw(ESC, 'E', on ? 1 : 0);
    }

    /** {@code GS ! n}: tamanho do caractere (1 a 8 vezes na largura e na altura). */
    public EscPosBuilder size(int widthMul, int heightMul) {
        int w = Math.max(1, Math.min(8, widthMul)) - 1;
        int h = Math.max(1, Math.min(8, heightMul)) - 1;
        return raw(GS, '!', (w << 4) | h);
    }

    /** {@code ESC a n}: alinhamento (0 esquerda, 1 centro, 2 direita). */
    public EscPosBuilder align(int n) {
        return raw(ESC, 'a', n);
    }

    /** Texto no charset escolhido (caracteres sem representação viram '?'). */
    public EscPosBuilder text(String s) {
        out.writeBytes(s.getBytes(charset));
        return this;
    }

    /** Texto seguido de quebra de linha (LF). */
    public EscPosBuilder line(String s) {
        return text(s).raw('\n');
    }

    /** {@code ESC d n}: avança n linhas. */
    public EscPosBuilder feed(int lines) {
        if (lines <= 0) return this;
        return raw(ESC, 'd', Math.min(lines, 255));
    }

    /** {@code GS V 0}: corte total. */
    public EscPosBuilder fullCut() {
        return raw(GS, 'V', 0);
    }

    /** {@code GS V 1}: corte parcial (deixa um ponto preso). */
    public EscPosBuilder partialCut() {
        return raw(GS, 'V', 1);
    }

    /** {@code ESC p 0 t1 t2}: pulso no conector da gaveta de dinheiro. */
    public EscPosBuilder openDrawer() {
        return raw(ESC, 'p', 0, 25, 250);
    }

    /** {@code ESC B n t}: bipe (n vezes, t × 50 ms) — suportado pela maioria das térmicas nacionais. */
    public EscPosBuilder beep(int times, int duration) {
        return raw(ESC, 'B', times, duration);
    }

    /** Bytes soltos. */
    public EscPosBuilder raw(int... bytes) {
        for (int b : bytes) out.write(b);
        return this;
    }

    public byte[] build() {
        return out.toByteArray();
    }
}
