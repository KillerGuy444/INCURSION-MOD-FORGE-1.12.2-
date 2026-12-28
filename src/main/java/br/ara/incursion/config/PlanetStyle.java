package br.ara.incursion.config;

/** Aparência do planeta de uma realidade. */
public class PlanetStyle {
    public String texture = "incursion:textures/planets/terra.png";
    public String atmosphereColor = "#4FA8FF";
    public float sizeMultiplier = 1.0F;
    public float rotationSpeed = 1.0F;

    public PlanetStyle() {}

    public PlanetStyle(String texture, String atmosphereColor) {
        this.texture = "incursion:textures/planets/" + texture + ".png";
        this.atmosphereColor = atmosphereColor;
    }
}
