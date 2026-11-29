package br.com.pizzariarhino.printer.lgpd;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Regras de anonimização dos dados do cliente. */
public final class Anonymizer {

    private Anonymizer() {
    }

    /** "Maria da Silva" → "M. D. S."; nulo ou vazio → nulo. */
    public static String initials(String name) {
        if (name == null || name.isBlank()) return null;
        return Arrays.stream(name.trim().split("\\s+"))
                .map(w -> w.replaceAll("[^\\p{L}\\p{N}]", ""))
                .filter(w -> !w.isEmpty())
                .map(w -> w.substring(0, 1).toUpperCase() + ".")
                .collect(Collectors.joining(" "));
    }

    /** "41999998888" → "****8888" (só os 4 últimos dígitos); nulo ou sem dígitos → nulo. */
    public static String lastDigits(String phone) {
        if (phone == null) return null;
        String d = phone.replaceAll("\\D", "");
        if (d.isEmpty()) return null;
        return "****" + (d.length() <= 4 ? d : d.substring(d.length() - 4));
    }
}
