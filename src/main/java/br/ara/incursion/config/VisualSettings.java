package br.ara.incursion.config;

/** Configurações visuais, enviadas do servidor para todos os clientes. */
public class VisualSettings {
    public String hudTitle = "Incursion %s e %s";
    public String hudTitleColor = "#FFFFFF";
    public String hudTimerColor = "#FF5555";
    public float hudScale = 1.4F;
    public int hudOffsetY = 24;

    public float skyAzimuth = 180F;
    public float skyElevation = 38F;
    public float skyStartSeparation = 140F;
    public float skyEndSeparation = 44F;
    public float skyStartSize = 5F;
    public float skyEndSize = 14F;
    /** Tamanho do planeta invasor no zero, em graus (máximo 65). */
    public float skyFinalSize = 65F;
    /** A tempestade começa quando faltarem estes segundos. */
    public int stormSeconds = 120;
    public float windStrength = 0.02F;
    public String stormSkyColor = "#8A0A0A";
    /** Duração exata do seu trecho de música: ela começa este tempo antes do impacto. */
    public float musicSeconds = 40F;
    public float musicVolume = 0.5F;
    /** O planeta toca o chão quando faltarem estes segundos. */
    public int collisionSeconds = 28;
    public float invaderSize = 200F;
    /** Posição no espaço: azimute 225 = nordeste; altura e tamanho em graus. */
    public float spaceAzimuth = 225F;
    public float spaceElevation = 40F;
    public float spaceSize = 22F;
    /** O planeta invasor é um "outro planeta Terra", com os continentes. */
    public boolean invaderLooksLikeEarth = true;
    /** Distância (ao norte) do ponto de impacto no início. */
    public int invaderOffset = 140;
    /** Duração da cena no espaço. */
    public int spaceSeconds = 16;
    /** Distância do ponto de impacto até o jogador, em blocos. */
    public int impactDistance = 90;
    /** false = sem cratera, lava nem fogo. */
    public boolean destroyTerrain = true;
    /** Raio da cratera. Diminua se o jogo travar. */
    public int craterRadius = 60;

    public String skyTintColor = "#5A1030";
    public float skyTintStrength = 0.65F;
    public float screenTintStrength = 0.18F;
    public float cameraShake = 1.0F;
    public float soundPitch = 1.0F;
    public String explosionColor = "#FFB050";
    public int explosionParticles = 900;
}
