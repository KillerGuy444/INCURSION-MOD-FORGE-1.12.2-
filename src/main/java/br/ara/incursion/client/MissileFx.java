package br.ara.incursion.client;

import br.ara.incursion.util.PlanetPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumParticleTypes;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Desenho dos mísseis subindo até o planeta e dos que ele manda de volta. */
final class MissileFx {
    private static final int FLIGHT = 100;
    private static final List<double[]> MISSILES = new ArrayList<>();

    private MissileFx() {}

    static void clear() {
        MISSILES.clear();
    }

    static void add(int x, int y, int z, int kind) {
        MISSILES.add(new double[]{x, y, z, kind, 0});
    }

    private static double[] position(double[] m, double t, float azimuth) {
        double az = Math.toRadians(azimuth), el = Math.toRadians(PlanetPath.ELEVATION);
        double dx = -Math.sin(az) * Math.cos(el), dy = Math.sin(el), dz = Math.cos(az) * Math.cos(el);
        t = Math.max(0, Math.min(1, t));
        if (m[3] == -4) {
            // vem do planeta até o chão
            double left = 1 - t;
            return new double[]{m[0] + 0.5 + dx * 220 * left, m[1] + dy * 220 * left, m[2] + 0.5 + dz * 220 * left};
        }
        // sobe na vertical e faz a curva em direção ao planeta
        double a = 2 * (1 - t) * t, b = t * t;
        return new double[]{m[0] + dx * 260 * b, m[1] + 110 * a + dy * 260 * b, m[2] + dz * 260 * b};
    }

    static void tick(float azimuth) {
        Minecraft mc = Minecraft.getMinecraft();
        for (Iterator<double[]> it = MISSILES.iterator(); it.hasNext(); ) {
            double[] m = it.next();
            double[] p = position(m, ++m[4] / FLIGHT, azimuth);
            mc.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, true, p[0], p[1], p[2], 0, -0.05, 0);
            if (m[4] >= FLIGHT) {
                if (m[3] != -4) {
                    mc.world.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, true, p[0], p[1], p[2], 0, 0, 0);
                }
                it.remove();
            }
        }
    }

    static void render(double camX, double camY, double camZ, float partialTicks, float azimuth) {
        if (MISSILES.isEmpty()) {
            return;
        }
        GlStateManager.disableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (double[] m : MISSILES) {
            double[] p = position(m, (m[4] + partialTicks) / FLIGHT, azimuth);
            double[] q = position(m, (m[4] + partialTicks + 1) / FLIGHT, azimuth);
            double fx = q[0] - p[0], fy = q[1] - p[1], fz = q[2] - p[2];
            double len = Math.sqrt(fx * fx + fy * fy + fz * fz) + 1e-6;
            fx /= len;
            fy /= len;
            fz /= len;
            boolean dark = m[3] != -2;
            float r = dark ? 0.45F : 0.9F, g = dark ? 0.1F : 0.9F, b = dark ? 0.14F : 0.92F;
            double x = p[0] - camX, y = p[1] - camY, z = p[2] - camZ;
            part(buffer, x, y, z, fx, fy, fz, -1.6, 1.4, 0.45, 0.45, r, g, b);
            part(buffer, x, y, z, fx, fy, fz, 1.4, 2.4, 0.45, 0.02, 0.75F, 0.15F, 0.12F);
            part(buffer, x, y, z, fx, fy, fz, -3.6, -1.6, 0.02, 0.4, 1F, 0.65F, 0.1F);
        }
        tess.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.enableCull();
    }

    /** Um trecho do míssil: tronco de pirâmide quadrada ao longo da direção (fx, fy, fz). */
    private static void part(BufferBuilder buffer, double x, double y, double z, double fx, double fy, double fz,
                             double from, double to, double wideFrom, double wideTo, float r, float g, float b) {
        double ux = -fz, uz = fx, ul = Math.sqrt(ux * ux + uz * uz);
        if (ul < 1e-3) {
            ux = 1;
            uz = 0;
            ul = 1;
        }
        ux /= ul;
        uz /= ul;
        double vx = fy * uz, vy = fz * ux - fx * uz, vz = -fy * ux;
        int[][] ring = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int i = 0; i < 4; i++) {
            int[] a = ring[i], c = ring[(i + 1) % 4];
            float shade = 1F - i * 0.14F;
            double[][] points = {{from, wideFrom, a[0], a[1]}, {from, wideFrom, c[0], c[1]},
                    {to, wideTo, c[0], c[1]}, {to, wideTo, a[0], a[1]}};
            for (double[] p : points) {
                buffer.pos(x + fx * p[0] + (ux * p[2] + vx * p[3]) * p[1], y + fy * p[0] + vy * p[3] * p[1],
                        z + fz * p[0] + (uz * p[2] + vz * p[3]) * p[1])
                        .color(r * shade, g * shade, b * shade, 1F).endVertex();
            }
        }
    }
}
