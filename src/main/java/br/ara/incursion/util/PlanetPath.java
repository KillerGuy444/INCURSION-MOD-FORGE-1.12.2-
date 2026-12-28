package br.ara.incursion.util;

/** Descida do planeta invasor, com as mesmas contas no servidor e no cliente. */
public final class PlanetPath {
    private static final double START_HEIGHT = 500, DEPTH = 10;

    private PlanetPath() {}

    /** Ticks antes do zero em que o planeta chega à altura do chão do ponto de impacto. */
    public static double nominal(double total) {
        return Math.min(800, total * 0.6);
    }

    /** Altura da base da esfera em relação ao chão do ponto de impacto. */
    public static double bottom(double left, double total) {
        double n = nominal(total);
        if (left > n) {
            return START_HEIGHT * Math.pow((left - n) / Math.max(1, total - n), 1.2);
        }
        return -DEPTH * Math.min(1, (n - left) / Math.max(1, n));
    }

    /** 0 no toque, 1 no zero da contagem. */
    public static double damage(double left, double collisionLeft) {
        return Math.max(0, Math.min(1, (collisionLeft - left) / Math.max(1, collisionLeft)));
    }

    public static double craterRadius(double damage, double max) {
        return damage <= 0 ? 0 : 10 + (max - 10) * Math.pow(damage, 0.7);
    }
}
