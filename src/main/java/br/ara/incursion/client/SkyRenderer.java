package br.ara.incursion.client;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/** Planeta invasor no céu durante a contagem regressiva. */
final class SkyRenderer {
    private SkyRenderer() {}

    static void render(IncursionState s, float partialTicks, double time) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || s.visual == null) {
            return;
        }
        VisualSettings v = s.visual;
        double distance = Math.max(64, mc.gameSettings.renderDistanceChunks * 16);
        // posição do jogador interpolada: é a origem do desenho do mundo
        double px = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double py = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double pz = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;

        GlStateManager.pushMatrix();
        GlStateManager.translate(0, viewer.getEyeHeight(), 0);
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);

        float storm = ClientIncursion.storm();
        if (storm > 0) {
            redSky(PlanetMesh.rgb(v.stormSkyColor), 0.8F * storm, distance * 1.04);
        }

        planet(s, viewer, px, py, pz, distance * 1.3, partialTicks, time);
        GlStateManager.translate(0, -viewer.getEyeHeight(), 0);
        ClientEffects.render(px, py, pz, partialTicks);

        GlStateManager.popMatrix();
    }

    /** Cúpula vermelha atrás do planeta; o terreno continua na frente. */
    private static void redSky(float[] c, float alpha, double radius) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int j = 0; j < 12; j++) {
            for (int i = 0; i < 24; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] corner : corners) {
                    double lat = Math.PI * corner[1] / 12 - Math.PI / 2;
                    double lon = Math.PI * 2 * corner[0] / 24;
                    buffer.pos(Math.cos(lat) * Math.cos(lon) * radius, Math.sin(lat) * radius,
                            Math.cos(lat) * Math.sin(lon) * radius).color(c[0], c[1], c[2], alpha).endVertex();
                }
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }

    /** O planeta é um objeto do mundo: desce até o ponto de impacto e afunda nele. */
    private static void planet(IncursionState s, Entity viewer, double px, double py, double pz,
                               double limit, float partialTicks, double time) {
        VisualSettings v = s.visual;
        double az = Math.toRadians(v.skyAzimuth), el = Math.toRadians(v.skyElevation);
        double dirX = -Math.sin(az), dirZ = Math.cos(az);
        boolean fixed = s.hasImpact && viewer.dimension == s.impactDim;
        double ix = fixed ? s.impactX : px + dirX * v.impactDistance;
        double iy = fixed ? s.impactY : py;
        double iz = fixed ? s.impactZ : pz + dirZ * v.impactDistance;

        double left = s.remainingTicks - partialTicks;
        double contact = v.contactSeconds * 20;
        double radius = v.planetRadius * s.styleB.sizeMultiplier;
        double away = PlanetPath.distance(left, s.totalTicks, contact);
        double after = v.aftermathSeconds * 20;
        double impact = PlanetPath.impact(left, contact, after);
        // atravessa o chão com força: no fim está mais da metade enterrado
        double sink = 1.1 * radius * Math.pow(impact, 0.8);

        // tudo relativo aos olhos da câmera
        double x = ix + dirX * Math.cos(el) * away - px;
        double y = iy + radius - sink + Math.sin(el) * away - (py + viewer.getEyeHeight());
        double z = iz + dirZ * Math.cos(el) * away - pz;
        // longe demais para o jogo desenhar: aproxima e encolhe, mantendo o tamanho na tela
        double k = Math.min(1, limit / (Math.sqrt(x * x + y * y + z * z) + radius));
        x *= k;
        y *= k;
        z *= k;
        radius *= k;
        float spin = (float) ((s.totalTicks - Math.max(left, contact)) * 0.08 * s.styleB.rotationSpeed);
        VoxelPlanet.render(s.styleB, x, y, z, radius, spin, impact, contact + after);
        if (impact == 0 && Math.sqrt(x * x + y * y + z * z) > radius * 1.4) {
            PlanetMesh.atmosphere(s.styleB, x, y, z, radius * 1.12, 0, 0, 0, 0.6F);
        }
    }
}
