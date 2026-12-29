package br.ara.incursion.util;

/**
 * Aproximação em linha reta, na diagonal. "gap" é quanto falta (em blocos) para o planeta
 * encostar no ponto de impacto; o toque acontece exatamente no 00:00.
 */
public final class PlanetPath {
    public static final double FAR_GAP = 2600, COUNTDOWN_GAP = 900, ELEVATION = 38;
    /** Ticks de destruição visível depois do 00:00. */
    public static final int AFTER = 400;
    /** Ticks da câmera subindo até o espaço, antes da cena dos planetas. */
    public static final int INTRO = 140;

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
