package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/** Esferas texturizadas, atmosfera e fragmentação dos planetas. */
final class PlanetMesh {
    private static final int LON = 48, LAT = 24, PATCH = 4;

    private PlanetMesh() {}

    static float[] rgb(String hex) {
        try {
            int c = Integer.parseInt(hex.replace("#", ""), 16);
            return new float[]{(c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F};
        } catch (RuntimeException e) {
            return new float[]{1, 1, 1};
        }
    }

    private static double[] normal(int i, int j, double spin) {
        double lat = Math.PI * j / LAT - Math.PI / 2;
        double lon = 2 * Math.PI * i / LON + spin;
        return new double[]{Math.cos(lat) * Math.cos(lon), Math.sin(lat), -Math.cos(lat) * Math.sin(lon)};
    }

    /**
     * @param shatter 0 = planeta inteiro; acima disso, os pedaços se afastam.
     */
    static void planet(PlanetStyle style, double cx, double cy, double cz, double r, double spin, double shatter) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(style.texture));
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.color(1, 1, 1, 1);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        Random random = new Random(style.texture.hashCode());
        for (int pj = 0; pj < LAT; pj += PATCH) {
            for (int pi = 0; pi < LON; pi += PATCH) {
                double[] dir = normal(pi + PATCH / 2, pj + PATCH / 2, spin);
                double speed = r * shatter * (0.8 + random.nextDouble() * 2.4);
                double shrink = 1.0 / (1.0 + shatter * (0.3 + random.nextDouble()));
                for (int j = pj; j < pj + PATCH; j++) {
                    for (int i = pi; i < pi + PATCH; i++) {
                        int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                        for (int[] k : corners) {
                            double[] n = normal(k[0], k[1], spin);
                            // cada pedaço encolhe em torno do próprio centro enquanto voa
                            double x = dir[0] + (n[0] - dir[0]) * shrink;
                            double y = dir[1] + (n[1] - dir[1]) * shrink;
                            double z = dir[2] + (n[2] - dir[2]) * shrink;
                            float light = (float) (0.22 + 0.85 * Math.max(0, n[0] * -0.35 + n[1] * 0.55 + n[2] * 0.75));
                            light = Math.min(1, light);
                            float heat = (float) Math.min(1, shatter * 1.5);
                            buffer.pos(cx + x * r + dir[0] * speed, cy + y * r + dir[1] * speed, cz + z * r + dir[2] * speed)
                                    .tex((double) k[0] / LON, 1.0 - (double) k[1] / LAT)
                                    .color(light + (1 - light) * heat, light * (1 - 0.45F * heat),
                                            light * (1 - 0.7F * heat), 1F)
                                    .endVertex();
                        }
                    }
                }
            }
        }
        tess.draw();
    }

    /** Brilho nas bordas; (ex, ey, ez) é a posição da câmera. */
    static void atmosphere(PlanetStyle style, double cx, double cy, double cz, double r,
                           double ex, double ey, double ez, float strength) {
        float[] c = rgb(style.atmosphereColor);
        additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        double outer = r * 1.08;
        for (int j = 0; j < LAT; j++) {
            for (int i = 0; i < LON; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double[] n = normal(k[0], k[1], 0);
                    double x = cx + n[0] * outer, y = cy + n[1] * outer, z = cz + n[2] * outer;
                    double vx = ex - x, vy = ey - y, vz = ez - z;
                    double facing = (n[0] * vx + n[1] * vy + n[2] * vz) / Math.sqrt(vx * vx + vy * vy + vz * vz);
                    float alpha = facing <= 0 ? 0 : (float) Math.pow(1 - facing, 2) * strength;
                    buffer.pos(x, y, z).color(c[0], c[1], c[2], alpha).endVertex();
                }
            }
        }
        tess.draw();
        restore();
    }

    /** Esfera lisa e luminosa (bola de fogo). */
    static void glow(double cx, double cy, double cz, double r, float[] c, float alpha) {
        additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int j = 0; j < LAT; j++) {
            for (int i = 0; i < LON; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double[] n = normal(k[0], k[1], 0);
                    buffer.pos(cx + n[0] * r, cy + n[1] * r, cz + n[2] * r).color(c[0], c[1], c[2], alpha).endVertex();
                }
            }
        }
        tess.draw();
        restore();
    }

    static void additive() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
    }

    static void restore() {
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }
}
