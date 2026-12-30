package br.ara.incursion.util;

/**
 * Aproximação em linha reta, na diagonal. "gap" é quanto falta (em blocos) para o planeta
 * encostar no ponto de impacto; o toque acontece exatamente no 00:00.
 */
public final class PlanetPath {
    public static final double FAR_GAP = 2600, COUNTDOWN_GAP = 900, ELEVATION = 38;
    /** Ticks de destruição visível depois do 00:00. */
    public static final int AFTER = 400;
    /** Ticks de tela preta antes da cena no espaço. */
    public static final int INTRO = 60;

    /** Meteoros por tick e por jogador conforme os segundos que faltam. */
    public static double fireRate(double seconds) {
        double[][] table = {{300, 0}, {240, 0.012}, {120, 0.1}, {60, 0.4}, {45, 1.0}, {0, 1.3}};
        for (int i = 1; i < table.length; i++) {
            if (seconds >= table[i][0]) {
                double t = Math.max(0, (table[i - 1][0] - seconds) / (table[i - 1][0] - table[i][0]));
                return table[i - 1][1] + (table[i][1] - table[i - 1][1]) * Math.min(1, t);
            }
        }
        return 1.3;
    }

    private PlanetPath() {}

    /** Dias de espera: de muito longe até onde a contagem começa. */
    public static double loomingGap(double progress) {
        return FAR_GAP + (COUNTDOWN_GAP - FAR_GAP) * Math.max(0, Math.min(1, progress));
    }

    public static double gap(double left, double total) {
        return left <= 0 ? 0 : COUNTDOWN_GAP * Math.pow(Math.min(1, left / Math.max(1, total)), 1.1);
    }

    /** 0 no toque, 1 quando a destruição termina. */
    public static double damage(double left) {
        return Math.max(0, Math.min(1, -left / AFTER));
    }

    public static double craterRadius(double damage, double max) {
        return damage <= 0 ? 0 : 10 + (max - 10) * Math.pow(damage, 0.7);
    }
}
