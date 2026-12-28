package br.ara.incursion.util;

/** Trajetória do planeta e avanço da destruição (servidor e cliente usam as mesmas contas). */
public final class PlanetPath {
    private PlanetPath() {}

    /** Distância que falta até tocar o chão. */
    public static double distance(double left, double total, double contact) {
        if (left <= contact) {
            return 0;
        }
        return 700 * Math.pow((left - contact) / Math.max(1, total - contact), 1.2);
    }

    /** 0 no toque, 1 no fim (contagem já negativa, depois do zero). */
    public static double impact(double left, double contact, double after) {
        return Math.max(0, Math.min(1, (contact - left) / Math.max(1, contact + after)));
    }

    public static double craterRadius(double impact, double max) {
        return impact <= 0 ? 0 : 10 + (max - 10) * Math.pow(impact, 0.7);
    }
}
