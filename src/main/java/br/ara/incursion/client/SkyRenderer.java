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

import java.util.Random;

/** Céu: o planeta (um objeto com posição no mundo) e a realidade se quebrando. */
final class SkyRenderer {
    static final int ARRIVAL = 400;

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
            redSky(PlanetMesh.rgb(v.stormSkyColor), 0.8F * storm, view * 1.38);
        }
        if (s.hasImpact && s.styleB != null && viewer.dimension == s.impactDim) {
            planet(s, px, py + viewer.getEyeHeight(), pz, view * 1.3, partialTicks,
                    viewer.world.getTotalWorldTime() + partialTicks);
        }
        GlStateManager.translate(0, -viewer.getEyeHeight(), 0);
        ClientEffects.render(px, py, pz, partialTicks);
        GlStateManager.popMatrix();
    }

    private static void planet(IncursionState s, double ex, double ey, double ez, double limit,
                               float partialTicks, double time) {
        VisualSettings v = s.visual;
        double az = Math.toRadians(v.spaceAzimuth), el = Math.toRadians(PlanetPath.ELEVATION);
        double[] dir = {-Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el)};
        double radius = v.invaderSize * s.styleB.sizeMultiplier;
        double left = s.remainingTicks - partialTicks;
        double gap = s.looming ? PlanetPath.loomingGap(s.loomProgress) : PlanetPath.gap(left, s.totalTicks);
        double damage = s.looming ? 0 : PlanetPath.damage(left);

        double[] ground = ClientIncursion.ground(partialTicks);
        RealPlanet.Draw d = new RealPlanet.Draw();
        d.style = s.styleB;
        d.limit = limit;
        d.radius = radius;
        d.x = ground[0] + dir[0] * gap - ex;
        d.y = ground[1] + radius - 14 * damage + dir[1] * gap - ey;
        d.z = ground[2] + dir[2] * gap - ez;
        d.spin = time * 0.0004;
        d.crumble = damage * 0.45;

        float arrival = Math.max(0, ClientIncursion.arrival - partialTicks);
        float since = arrival > 0 ? ARRIVAL - arrival : ARRIVAL;
        d.alpha = Math.max(0, Math.min(1, (since - 25) / 50F)) * 0.96F;

        double length = Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z);
        double[] toward = {d.x / length, d.y / length, d.z / length};
        float fade = Math.min(1, arrival / 80F);
        if (arrival > 0) {
            hole(toward, limit * 1.02, since, fade);
        }
        if (d.alpha > 0.01F) {
            RealPlanet.draw(d, time);
        }
        if (arrival > 0) {
            glass(toward, limit * 0.97, since, fade);
        }
    }

    /** Ponto do céu a um ângulo theta do centro, na volta phi. */
    private static double[] at(double[] c, double theta, double phi, double distance) {
        double ul = Math.sqrt(c[0] * c[0] + c[2] * c[2]) + 1e-6;
        double ux = -c[2] / ul, uz = c[0] / ul;
        double vx = c[1] * uz, vy = c[2] * ux - c[0] * uz, vz = -c[1] * ux;
        double cos = Math.cos(theta), sin = Math.sin(theta), a = Math.cos(phi), b = Math.sin(phi);
        return new double[]{(c[0] * cos + (ux * a + vx * b) * sin) * distance, (c[1] * cos + vy * b * sin) * distance,
                (c[2] * cos + (uz * a + vz * b) * sin) * distance};
    }

    private static void flat() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.depthMask(false);
    }

    private static void vertex(BufferBuilder b, double[] p, float r, float g, float bl, float a) {
        b.pos(p[0], p[1], p[2]).color(r, g, bl, a).endVertex();
    }

    private static final int RAYS = 18;

    private static double edge(int i) {
        return Math.toRadians(11) * (0.8 + 0.4 * new Random(i % RAYS * 31 + 5).nextDouble());
    }

    /** O buraco escuro e estrelado por onde o planeta atravessa. */
    private static void hole(double[] c, double distance, float since, float alpha) {
        double open = Math.max(0, Math.min(1, (since - 20) / 30.0));
        if (open <= 0) {
            return;
        }
        flat();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < RAYS; i++) {
            vertex(buffer, at(c, 0, 0, distance), 0.07F, 0.05F, 0.13F, alpha);
            for (int k = i; k <= i + 1; k++) {
                vertex(buffer, at(c, edge(k) * open, Math.PI * 2 * k / RAYS, distance), 0.11F, 0.08F, 0.2F, alpha);
            }
        }
        tess.draw();
        Random random = new Random(3);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 90; i++) {
            double theta = Math.sqrt(random.nextDouble()) * Math.toRadians(8) * open;
            double phi = random.nextDouble() * Math.PI * 2;
            for (int k = 0; k < 4; k++) {
                double[] p = at(c, theta, phi, distance * 0.999);
                p[0] += (k == 1 || k == 2 ? 1 : -1) * distance * 0.0008;
                p[1] += (k < 2 ? 1 : -1) * distance * 0.0008;
                vertex(buffer, p, 1, 1, 1, alpha);
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }

    private static void line(BufferBuilder b, double[] from, double[] to, double width, float alpha) {
        double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        double sx = dy * from[2] - dz * from[1], sy = dz * from[0] - dx * from[2], sz = dx * from[1] - dy * from[0];
        double k = width / (Math.sqrt(sx * sx + sy * sy + sz * sz) + 1e-6);
        sx *= k;
        sy *= k;
        sz *= k;
        vertex(b, new double[]{from[0] + sx, from[1] + sy, from[2] + sz}, 0.93F, 0.97F, 1F, alpha);
        vertex(b, new double[]{from[0] - sx, from[1] - sy, from[2] - sz}, 0.93F, 0.97F, 1F, alpha);
        vertex(b, new double[]{to[0] - sx, to[1] - sy, to[2] - sz}, 0.93F, 0.97F, 1F, alpha);
        vertex(b, new double[]{to[0] + sx, to[1] + sy, to[2] + sz}, 0.93F, 0.97F, 1F, alpha);
    }

    /** Céu trincado como vidro: rachaduras radiais, anéis quebrados e estilhaços. */
    private static void glass(double[] c, double distance, float since, float alpha) {
        double grow = Math.min(1, since / 30.0);
        flat();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        double[] rings = {0, 3, 7, 13, 22, 36, 56, 80};
        double[][][] net = new double[RAYS][rings.length][];
        Random random = new Random(11);
        for (int i = 0; i < RAYS; i++) {
            for (int r = 0; r < rings.length; r++) {
                double theta = edge(i) + Math.toRadians(rings[r] * (0.85 + 0.3 * random.nextDouble())) * grow;
                double phi = Math.PI * 2 * i / RAYS + (random.nextDouble() - 0.5) * 0.12;
                net[i][r] = at(c, theta, phi, distance);
            }
        }
        for (int i = 0; i < RAYS; i++) {
            for (int r = 0; r < rings.length; r++) {
                double width = distance * 0.0028 * (1 - r * 0.09);
                if (r + 1 < rings.length) {
                    line(buffer, net[i][r], net[i][r + 1], width, alpha * 0.95F);
                }
                if (r == 0 || random.nextDouble() < 0.7) {
                    line(buffer, net[i][r], net[(i + 1) % RAYS][r], width * 0.7, alpha * 0.8F);
                }
            }
        }
        // estilhaços que se soltam da borda, giram e caem
        double t = Math.max(0, since - 25) / 20.0;
        for (int i = 0; i < 28 && t > 0; i++) {
            double phi = random.nextDouble() * Math.PI * 2;
            double theta = Math.toRadians(9 + random.nextDouble() * 4 + t * (1 + random.nextDouble() * 2.5));
            double[] p = at(c, theta, phi, distance * (0.95 - 0.015 * Math.min(t, 10)));
            p[1] -= distance * 0.004 * t * t * random.nextDouble();
            double size = distance * (0.012 + 0.03 * random.nextDouble());
            double turn = t * (random.nextDouble() - 0.5) * 3;
            float shade = random.nextBoolean() ? 0.95F : 0.3F;
            double cos = Math.cos(turn) * size, sin = Math.sin(turn) * size;
            double[][] shard = {{cos, sin, 0}, {-sin * 0.5, cos * 0.5, cos * 0.3}, {-cos * 0.8, -sin, sin * 0.2},
                    {sin * 0.4, -cos * 0.4, 0}};
            for (double[] q : shard) {
                vertex(buffer, new double[]{p[0] + q[0], p[1] + q[1], p[2] + q[2]},
                        shade * 0.9F, shade * 0.95F, Math.min(1, shade * 1.15F), alpha);
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }

    /** Cúpula vermelha atrás do planeta; o terreno continua na frente. */
    private static void redSky(float[] c, float alpha, double radius) {
        flat();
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
