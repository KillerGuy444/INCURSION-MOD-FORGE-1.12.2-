package br.ara.incursion.util;

/** Trajetória do planeta invasor, igual no servidor (destruição) e no cliente (desenho). */
public final class PlanetPath {
    private PlanetPath() {}

    /** Distância que falta até tocar o chão. */
    public static double distance(double left, double total, double contact) {
        if (left <= contact) {
            return 0;
        }
        return 700 * Math.pow((left - contact) / Math.max(1, total - contact), 1.2);
    }

    /** Quanto o planeta já afundou depois de tocar. */
    public static double sink(double left, double contact, double radius) {
        if (left >= contact) {
            return 0;
        }
        return 0.55 * radius * (1 - Math.max(0, left) / Math.max(1, contact));
    }

    /** Raio do círculo em que a esfera corta o chão. */
    public static double craterRadius(double sink, double radius) {
        double h = radius - sink;
        return Math.sqrt(Math.max(0, radius * radius - h * h));
    }
}
