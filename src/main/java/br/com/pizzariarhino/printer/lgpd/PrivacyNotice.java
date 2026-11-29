package br.com.pizzariarhino.printer.lgpd;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Texto do aviso de privacidade. O padrão fica em {@code resources/text/aviso-privacidade.txt};
 * a loja pode substituí-lo criando {@code aviso-privacidade.txt} na pasta de dados.
 * {@code {dias}} no texto vira o prazo de retenção configurado.
 */
public final class PrivacyNotice {

    private PrivacyNotice() {
    }

    /** Lê o aviso (o personalizado, se existir). */
    public static String load(Path override, int fullRetentionDays, int anonymizedRetentionDays) {
        String text;
        try {
            if (override != null && Files.exists(override)) {
                text = Files.readString(override, StandardCharsets.UTF_8);
            } else {
                try (InputStream in = PrivacyNotice.class.getResourceAsStream("/text/aviso-privacidade.txt")) {
                    text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException e) {
            text = "";
        }
        return text.replace("{dias}", String.valueOf(fullRetentionDays))
                .replace("{diasAnonimo}", String.valueOf(anonymizedRetentionDays));
    }
}
