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
    public boolean hasImpact;
    public int impactX, impactY, impactZ, impactDim;
    public PlanetStyle styleA;
    public PlanetStyle styleB;
    public VisualSettings visual;
}
