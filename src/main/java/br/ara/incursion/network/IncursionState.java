package br.ara.incursion.network;

import br.ara.incursion.config.PlanetStyle;
import br.ara.incursion.config.VisualSettings;

/** Retrato do evento, serializado em JSON. */
public class IncursionState {
    public enum Phase { IDLE, COUNTDOWN, CINEMATIC, OUTRO }

    public Phase phase = Phase.IDLE;
    public String codeA = "";
    public String codeB = "";
    public int totalTicks;
    public int remainingTicks;
    public int cinematicTicks;
    public int elapsedTicks;
    /** O planeta já surgiu no céu, mas a contagem ainda não começou. */
    public boolean looming;
    /** Ticks restantes da quebra da realidade (só no pacote de surgimento). */
    public int arrivalTicks;
    /** 0 quando o planeta surge, 1 quando a contagem começa. */
    public float loomProgress;
    public boolean hasImpact;
    public int impactX, impactY, impactZ, impactDim;
    /** true quando a hitbox do planeta encostou no chão. */
    public boolean collided;
    public int collisionTicks;
    /** Ticks até o impacto enquanto o planeta está só no céu. */
    public long etaTicks;
    /** Mísseis que já acertaram. */
    public int hits;
    /** Maior que zero: o planeta está indo embora. */
    public int repelTicks;
    public float repelGap;
    public PlanetStyle styleA;
    public PlanetStyle styleB;
    public VisualSettings visual;
}
