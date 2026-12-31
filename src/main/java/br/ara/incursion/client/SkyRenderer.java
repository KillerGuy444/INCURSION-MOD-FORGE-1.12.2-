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
        StormWind.render(viewer.ticksExisted + partialTicks, ClientIncursion.storm(), v.spaceAzimuth);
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
        if (s.retreatFrom > 0) {
            double away = 1 - Math.max(0, s.retreatLeft - partialTicks) / 400.0;
            gap = s.retreatFrom + (PlanetPath.FAR_GAP - s.retreatFrom) * away * away;
        }
        double damage = s.looming ? 0 : PlanetPath.damage(left);

        double[] ground = ClientIncursion.ground(partialTicks);
        RealPlanet.Draw d = new RealPlanet.Draw();
        d.style = ClientIncursion.invader(s);
        d.limit = limit;
        d.behindWorld = true;
        d.radius = radius;
        d.x = ground[0] + dir[0] * gap - ex;
        d.y = ground[1] + radius - 14 * damage + dir[1] * gap - ey;
        d.z = ground[2] + dir[2] * gap - ez;
        d.spin = 0;
        d.fire = s.looming ? 0 : (float) Math.max(0, Math.min(1, 1 - left / 4800));

        float arrival = Math.max(0, ClientIncursion.arrival - partialTicks);
        float since = arrival > 0 ? ARRIVAL - arrival : ARRIVAL;
        d.alpha = Math.max(0, Math.min(1, (since - 165) / 40F)) * 0.96F;
        if (s.exit) {
            // o planeta não some: encolhe para dentro do buraco
            double shrink = 1 - smooth((since - 90) / 250.0);
            d.radius *= arrival > 0 ? shrink : 0;
            d.alpha = d.radius > 1 ? 0.96F : 0;
        }

        double length = Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z);
        double[] toward = {d.x / length, d.y / length, d.z / length};
        float fade = Math.min(1, arrival / 40F);
        if (arrival > 0) {
            hole(toward, limit * 1.02, since, Math.min(1, arrival / 8F), s.exit);
        }
        if (d.alpha > 0.01F) {
            RealPlanet.draw(d, time);
            // depois de desenhado, x, y, z e raio já estão na escala usada na tela
            Missiles.planet = new double[]{d.x, d.y, d.z, d.radius};
        }
        if (arrival > 0 && !s.exit) {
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
    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static void hole(double[] c, double distance, float since, float alpha, boolean exit) {
        // o centro só se quebra depois que as rachaduras se conectam
        double open = exit ? smooth(since / 40.0) * (1 - smooth((since - 110) / 270.0))
                : Math.max(0, Math.min(1, (since - 150) / 14.0));
        if (open <= 0) {
            return;
        }
        flat();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < RAYS; i++) {
            double left = 1 - (exit ? 0 : closed(i, since));
            if (left <= 0) {
                continue;
            }
            vertex(buffer, at(c, 0, 0, distance), 0.07F, 0.05F, 0.13F, alpha);
            for (int k = i; k <= i + 1; k++) {
                vertex(buffer, at(c, edge(k) * open * left, Math.PI * 2 * k / RAYS, distance),
                        0.11F, 0.08F, 0.2F, alpha);
            }
        }
        tess.draw();
        Random random = new Random(3);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 90; i++) {
            double theta = Math.sqrt(random.nextDouble()) * Math.toRadians(8) * open;
            double phi = random.nextDouble() * Math.PI * 2;
            // as estrelas somem junto com o pedaço do céu que se fecha
            if (theta > Math.toRadians(8) * (1 - (exit ? 0 : closed((int) (phi / (Math.PI * 2) * RAYS), since)))) {
                continue;
            }
            for (int k = 0; k < 4; k++) {
                double[] p = at(c, theta, phi, distance * 0.999);
                p[0] += (k == 1 || k == 2 ? 1 : -1) * distance * 0.0008;
                p[1] += (k < 2 ? 1 : -1) * distance * 0.0008;
                vertex(buffer, p, 1, 1, 1, alpha);
            }
        }
        // cacos voltando para o lugar, um setor de cada vez
        for (int i = 0; i < RAYS; i++) {
            double done = (exit ? 0 : closed(i, since));
            if (done <= 0 || done >= 1) {
                continue;
            }
            for (int piece = 0; piece < 3; piece++) {
                double phi = Math.PI * 2 * (i + 0.2 + 0.3 * piece) / RAYS;
                double theta = edge(i) * (1 - done) + Math.toRadians((9 + piece * 4) * (1 - done));
                double size = Math.toRadians(1.3 + piece * 0.4);
                float a2 = (float) Math.min(1, done * 4) * 0.95F;
                double[][] shape = {{theta - size, phi}, {theta, phi + 0.14}, {theta + size, phi},
                        {theta, phi - 0.14}};
                for (double[] q : shape) {
                    vertex(buffer, at(c, Math.max(0, q[0]), q[1], distance * 0.998), 0.75F, 0.86F, 1F, a2);
                }
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }

    /** 0 = setor aberto; 1 = céu reconstruído. */
    private static double closed(int ray, float since) {
        int order = Math.floorMod(ray * 7, RAYS);
        double t = Math.max(0, Math.min(1, (since - 262 - order * 5) / 42.0));
        return t * t * (3 - 2 * t);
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

    /**
     * Uma rachadura por vez: cada raio cresce do centro para fora, depois os anéis as ligam.
     * No fim cada uma se apaga de uma ponta até a outra.
     */
    private static void glass(double[] c, double distance, float since, float alpha) {
        double[] rings = {0, 3, 7, 13, 22, 36, 56};
        double[][][] net = new double[RAYS][rings.length][];
        Random random = new Random(11);
        for (int i = 0; i < RAYS; i++) {
            for (int r = 0; r < rings.length; r++) {
                double theta = edge(i) + Math.toRadians(rings[r] * (0.85 + 0.3 * random.nextDouble()));
                double phi = Math.PI * 2 * i / RAYS + (random.nextDouble() - 0.5) * 0.12;
                net[i][r] = at(c, theta, phi, distance);
            }
        }
        flat();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int order = 0; order < RAYS; order++) {
            int i = order * 7 % RAYS;
            // a rachadura inteira: nasce em 5 ticks de intervalo e some a partir do tick 250
            crack(buffer, net[i], distance, (since - order * 5) / 24.0, (since - 250 - order * 4) / 45.0, alpha);
        }
        for (int order = 0; order < RAYS * 3; order++) {
            int i = order * 5 % RAYS, r = order % 3 * 2;
            double[][] link = {net[i][r], net[(i + 1) % RAYS][r]};
            crack(buffer, link, distance * 0.7, (since - 85 - order) / 12.0, (since - 235 - order) / 30.0, alpha * 0.85F);
        }
        // estilhaços saindo do centro quando ele se quebra
        double t = Math.max(0, since - 152) / 20.0;
        float shardAlpha = alpha * (float) Math.max(0, Math.min(1, (330 - since) / 60.0));
        for (int i = 0; i < 46 && t > 0 && shardAlpha > 0; i++) {
            double phi = random.nextDouble() * Math.PI * 2;
            double theta = Math.toRadians(random.nextDouble() * 10 + t * (3 + random.nextDouble() * 4));
            double[] p = at(c, theta, phi, distance * (0.95 - 0.02 * Math.min(t, 10)));
            p[1] -= distance * 0.004 * t * t * random.nextDouble();
            double size = distance * (0.01 + 0.035 * random.nextDouble());
            double turn = t * (random.nextDouble() - 0.5) * 3;
            float shade = random.nextBoolean() ? 0.95F : 0.4F;
            double cos = Math.cos(turn) * size, sin = Math.sin(turn) * size;
            double[][] shard = {{cos, sin, 0}, {-sin * 0.5, cos * 0.5, cos * 0.3}, {-cos * 0.8, -sin, sin * 0.2},
                    {sin * 0.4, -cos * 0.4, 0}};
            for (double[] q : shard) {
                vertex(buffer, new double[]{p[0] + q[0], p[1] + q[1], p[2] + q[2]},
                        shade * 0.9F, shade * 0.95F, Math.min(1, shade * 1.15F), shardAlpha);
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }

    /** Desenha só o trecho entre "erased" e "grown" (0 a 1) ao longo dos pontos. */
    private static void crack(BufferBuilder buffer, double[][] points, double distance, double grown,
                              double erased, float alpha) {
        int parts = points.length - 1;
        double from = Math.max(0, Math.min(1, erased)) * parts, to = Math.max(0, Math.min(1, grown)) * parts;
        for (int k = 0; k < parts; k++) {
            double a = Math.max(from - k, 0), b = Math.min(to - k, 1);
            if (b > a) {
                line(buffer, mix(points[k], points[k + 1], a), mix(points[k], points[k + 1], b),
                        distance * 0.0028 * (1 - 0.6 * k / parts), alpha);
            }
        }
    }

    private static double[] mix(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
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
