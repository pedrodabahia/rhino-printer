package br.com.pizzariarhino.printer.system.tray;

import br.com.pizzariarhino.printer.status.ConnectionState;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Desenha o ícone da bandeja: "R" na cor da marca com um ponto verde, amarelo ou vermelho. */
final class TrayIcons {

    private static final Color WINE = new Color(0x6f0507);
    private static final Color RED = new Color(0xb3121a);
    private static final Color GREEN = new Color(0x1f9d55);
    private static final Color YELLOW = new Color(0xffc400);
    private static final Color ERROR = new Color(0xe02424);

    private TrayIcons() {
    }

    /** Cor do ponto de status. */
    static Color colorFor(ConnectionState state, boolean printerOk) {
        return switch (state) {
            case CONNECTED -> printerOk ? GREEN : ERROR;
            case CONNECTING, RECONNECTING -> YELLOW;
            default -> ERROR;
        };
    }

    static BufferedImage draw(Color dot, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(RED);
        g.fillRoundRect(0, 0, size, size, size / 3, size / 3);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, (int) (size * 0.72)));
        var fm = g.getFontMetrics();
        g.drawString("R", (size - fm.stringWidth("R")) / 2 - size / 10, (size + fm.getAscent() - fm.getDescent()) / 2);
        int d = size / 2;
        g.setColor(dot);
        g.fillOval(size - d, size - d, d - 1, d - 1);
        g.setColor(WINE);
        g.setStroke(new BasicStroke(Math.max(1, size / 16f)));
        g.drawOval(size - d, size - d, d - 1, d - 1);
        g.dispose();
        return img;
    }
}
