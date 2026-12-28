package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;

/** Planetas no céu do mundo durante a contagem regressiva. */
final class SkyRenderer {
    private SkyRenderer() {}

    static void render(IncursionState s, float partialTicks, double time) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || s.visual == null) {
            return;
        }
        VisualSettings v = s.visual;
        double p = Math.pow(ClientIncursion.progress(partialTicks), 1.3);
        double distance = Math.max(32, mc.gameSettings.renderDistanceChunks * 16 * 0.95);
        double separation = lerp(v.skyStartSeparation, v.skyEndSeparation, p);
        double size = lerp(v.skyStartSize, v.skyEndSize, p);

        GlStateManager.pushMatrix();
        GlStateManager.translate(0, viewer.getEyeHeight(), 0);
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);

        draw(s.styleA, v.skyAzimuth - separation / 2, v.skyElevation, distance, size, time);
        draw(s.styleB, v.skyAzimuth + separation / 2, v.skyElevation, distance, size, -time);

        GlStateManager.enableFog();
        GlStateManager.popMatrix();
    }

    private static void draw(PlanetStyle style, double azimuth, double elevation, double distance,
                             double angularRadius, double time) {
        double az = Math.toRadians(azimuth), el = Math.toRadians(elevation);
        // azimute no padrão do Minecraft: 0 = sul, 180 = norte
        double x = -Math.sin(az) * Math.cos(el) * distance;
        double y = Math.sin(el) * distance;
        double z = Math.cos(az) * Math.cos(el) * distance;
        double r = distance * Math.sin(Math.toRadians(angularRadius * style.sizeMultiplier));
        // recua o centro para a esfera caber dentro do plano de corte
        double pull = distance / (distance + r);
        x *= pull;
        y *= pull;
        z *= pull;
        r *= pull;
        PlanetMesh.planet(style, x, y, z, r, time * 0.004 * style.rotationSpeed, 0);
        PlanetMesh.atmosphere(style, x, y, z, r, 0, 0, 0, 0.9F);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
