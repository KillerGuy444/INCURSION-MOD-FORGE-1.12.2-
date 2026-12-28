package br.ara.incursion.util;

import java.util.regex.Pattern;

/** Converte "L0004", "l•0004" ou "0004" em "L•0004", preservando o restante como digitado. */
public final class RealityCode {
    private static final Pattern PREFIX = Pattern.compile("^[Ll](?:[•·.\\-]|(?=\\d))");
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_\\-]{1,16}");

    private RealityCode() {}

    public static String display(String raw) {
        String rest = PREFIX.matcher(raw.trim()).replaceFirst("");
        if (!VALID.matcher(rest).matches()) {
            throw new IllegalArgumentException("Código de realidade inválido: " + raw);
        }
        return "L•" + rest;
    }
}
