package br.ara.incursion.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TimeParser {
    private static final Pattern FORMAT = Pattern.compile("(?:(\\d{1,5})h)?(?:(\\d{1,5})m)?(?:(\\d{1,5})s)?");
    private static final long MAX_SECONDS = 24 * 3600;

    private TimeParser() {}

    /** Aceita 30s, 5m, 2h, 1h30m. Máximo de 24 horas. */
    public static int parseSeconds(String text) {
        Matcher m = FORMAT.matcher(text.toLowerCase(java.util.Locale.ROOT));
        if (text.isEmpty() || !m.matches()) {
            throw new IllegalArgumentException("Tempo inválido: " + text + " (ex.: 30s, 5m, 1h30m)");
        }
        long total = part(m, 1) * 3600 + part(m, 2) * 60 + part(m, 3);
        if (total <= 0 || total > MAX_SECONDS) {
            throw new IllegalArgumentException("O tempo deve ficar entre 1s e 24h");
        }
        return (int) total;
    }

    private static long part(Matcher m, int group) {
        return m.group(group) == null ? 0 : Long.parseLong(m.group(group));
    }

    public static String format(int seconds) {
        int h = seconds / 3600, m = seconds / 60 % 60, s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }
}
