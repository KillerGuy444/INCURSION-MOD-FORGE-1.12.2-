package br.ara.incursion.client;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/** Céu durante a contagem. O planeta tem posição fixa no mundo e não acompanha o jogador. */
final class SkyRenderer {
    private SkyRenderer() {}

    static void render(IncursionState s, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || s.visual == null) {
            return;
        }
        VisualSettings v = s.visual;
        double view = Math.max(64, mc.gameSettings.renderDistanceChunks * 16);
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
            redSky(PlanetMesh.rgb(v.stormSkyColor), 0.8F * storm, view * 1.2);
        }
        if (s.hasImpact && viewer.dimension == s.impactDim) {
            planet(s, px, py + viewer.getEyeHeight(), pz, view * 1.25, partialTicks);
        }
        GlStateManager.translate(0, -viewer.getEyeHeight(), 0);
        ClientEffects.render(px, py, pz, partialTicks);
        GlStateManager.popMatrix();
    }

    private static void planet(IncursionState s, double ex, double ey, double ez, double limit, float partialTicks) {
        double left = s.remainingTicks - partialTicks;
        double radius = s.visual.invaderSize;
        double x = s.impactX - ex;
        double y = s.impactY + PlanetPath.bottom(left, s.totalTicks) + radius - ey;
        double z = s.impactZ - ez;
        double damage = s.collided ? PlanetPath.damage(left, s.collisionTicks) : 0;

        // quanto mais longe, mais o planeta se mistura com a cor do céu
        double gap = Math.max(0, Math.sqrt(x * x + y * y + z * z) - radius);
        float alpha = (float) (1 - Math.min(0.6, gap / 800));
        float[] c = PlanetMesh.rgb(s.styleB.atmosphereColor);
        float[] tint = {0.75F + 0.25F * c[0], 0.75F + 0.25F * c[1], 0.75F + 0.25F * c[2]};
        if (ClientIncursion.storm() > 0) {
            tint[1] *= 1 - 0.3F * ClientIncursion.storm();
            tint[2] *= 1 - 0.35F * ClientIncursion.storm();
        }
        float spin = (float) ((s.totalTicks - Math.max(left, PlanetPath.nominal(s.totalTicks))) * 0.04);
        VoxelPlanet.renderSky(tint, alpha, new Vec3d(x, y, z), radius, spin, damage, limit);
        PlanetMesh.limit = limit;
        PlanetMesh.atmosphere(s.styleB, x, y, z, radius * 1.12, 0, 0, 0, 0.6F);
        PlanetMesh.limit = 0;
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
}
