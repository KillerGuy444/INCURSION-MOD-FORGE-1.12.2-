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
    /** Segundos até o choque, para o Temporizador. */
    public int secondsLeft;
    /** Mundo salvo: o planeta recua a partir de retreatFrom e depois sai pelo céu quebrado. */
    public float retreatFrom;
    public int retreatLeft;
    public boolean exit;
    public boolean hasImpact;
    public int impactX, impactY, impactZ, impactDim;
    /** true quando a hitbox do planeta encostou no chão. */
    public boolean collided;
    public int collisionTicks;
    public PlanetStyle styleA;
    public PlanetStyle styleB;
    public VisualSettings visual;
}
