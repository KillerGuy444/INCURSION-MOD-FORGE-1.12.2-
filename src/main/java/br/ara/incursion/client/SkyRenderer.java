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
        if (mc.world.provider.isSurfaceWorld() && s.styleB != null) {
            planet(s, viewer, px, py + viewer.getEyeHeight(), pz, view * 1.35, partialTicks);
        }
        GlStateManager.translate(0, -viewer.getEyeHeight(), 0);
        ClientEffects.render(px, py, pz, partialTicks);
        GlStateManager.popMatrix();
    }

    /** Direção no céu, no padrão de azimute do Minecraft. */
    private static double[] direction(double azimuth, double elevation) {
        double az = Math.toRadians(azimuth), el = Math.toRadians(elevation);
        return new double[]{-Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el)};
    }

    /**
     * Antes da contagem o planeta está no espaço, na diagonal. Na contagem ele desce
     * até o ponto de impacto, fixo no mundo.
     */
    private static void planet(IncursionState s, Entity viewer, double ex, double ey, double ez,
                               double limit, float partialTicks) {
        VisualSettings v = s.visual;
        double time = viewer.ticksExisted + partialTicks;
        float arrival = Math.max(0, ClientIncursion.arrival - partialTicks);
        double[] dir = direction(v.spaceAzimuth, v.spaceElevation);
        double far = 900;

        RealPlanet.Draw d = new RealPlanet.Draw();
        d.style = s.styleB;
        d.limit = limit;
        d.x = dir[0] * far;
        d.y = dir[1] * far;
        d.z = dir[2] * far;
        d.radius = far * Math.sin(Math.toRadians(Math.min(40, v.spaceSize * s.styleB.sizeMultiplier)));
        d.spin = viewer.world.getTotalWorldTime() * 0.0002;
        d.alpha = arrival > 100 ? 0 : (1 - arrival / 100) * 0.94F;

        if (!s.looming && s.hasImpact && viewer.dimension == s.impactDim) {
            double left = s.remainingTicks - partialTicks;
            double n = PlanetPath.nominal(s.totalTicks);
            double w = 1 - Math.max(0, left - n) / Math.max(1, s.totalTicks - n);
            w = w * w * w;
            double radius = v.invaderSize;
            double y = s.impactY + PlanetPath.bottom(left, s.totalTicks) + radius - ey;
            d.x += (s.impactX - ex - d.x) * w;
            d.y += (y - d.y) * w;
            d.z += (s.impactZ - ez - d.z) * w;
            d.radius += (radius - d.radius) * w;
            d.crumble = s.collided ? PlanetPath.damage(left, s.collisionTicks) : 0;
        }
        if (d.alpha > 0.01F) {
            RealPlanet.draw(d, time);
        }
        if (arrival > 0) {
            cracks(dir, limit * 0.9, arrival);
        }
    }

    /** Rachaduras no céu, como vidro quebrando, em volta de onde o planeta surge. */
    private static void cracks(double[] dir, double distance, float arrival) {
        double grow = Math.min(1, (160 - arrival) / 25.0);
        float alpha = (float) Math.min(1, arrival / 60.0);
        double cx = dir[0] * distance, cy = dir[1] * distance, cz = dir[2] * distance;
        double ul = Math.sqrt(dir[0] * dir[0] + dir[2] * dir[2]) + 1e-6;
        double ux = -dir[2] / ul, uz = dir[0] / ul;
        double vx = dir[1] * uz, vy = dir[2] * ux - dir[0] * uz, vz = -dir[1] * ux;
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        java.util.Random random = new java.util.Random(99);
        for (int ray = 0; ray < 16; ray++) {
            double angle = ray * Math.PI / 8 + random.nextDouble() * 0.3;
            double a = 0, b = 0;
            for (int step = 0; step < 9; step++) {
                double bend = angle + (random.nextDouble() - 0.5) * 1.3;
                double length = distance * 0.075 * grow;
                double na = a + Math.cos(bend) * length, nb = b + Math.sin(bend) * length;
                double width = distance * 0.006 * (1 - step / 10.0);
                double pa = -Math.sin(bend) * width, pb = Math.cos(bend) * width;
                double[][] quad = {{a + pa, b + pb}, {a - pa, b - pb}, {na - pa, nb - pb}, {na + pa, nb + pb}};
                for (double[] q : quad) {
                    buffer.pos(cx + ux * q[0] + vx * q[1], cy + vy * q[1], cz + uz * q[0] + vz * q[1])
                            .color(0.75F, 0.9F, 1F, alpha).endVertex();
                }
                a = na;
                b = nb;
            }
        }
        tess.draw();
        PlanetMesh.restore();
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
