package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Esferas texturizadas, atmosfera e fragmentação dos planetas. */
final class PlanetMesh {
    private static final int LON = 48, LAT = 24, RLON = 128, RLAT = 64;

    /** Quando maior que zero, comprime o que passaria do alcance de desenho do jogo. */
    static double limit;

    private PlanetMesh() {}

    /** Aproxima pontos distantes ao longo da linha de visão: mesma posição na tela, sem corte. */
    static double compress(double x, double y, double z, double max) {
        double d = Math.sqrt(x * x + y * y + z * z);
        double near = max * 0.6;
        return max <= 0 || d <= near ? 1 : (near + (max - near) * (1 - near / d)) / d;
    }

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

    private static final Map<String, Relief> CACHE = new HashMap<>();

    /** Montanhas e vales tirados do brilho da textura. */
    private static final class Relief {
        final double[][] height = new double[RLON + 1][RLAT + 1];
        final double[][][] normals = new double[RLON + 1][RLAT + 1][];
    }

    private static double[] point(double[][] height, int i, int j) {
        int wi = Math.floorMod(i, RLON);
        int cj = Math.max(0, Math.min(RLAT, j));
        double lat = Math.PI * cj / RLAT - Math.PI / 2;
        double lon = 2 * Math.PI * wi / RLON;
        double r = height[wi][cj];
        return new double[]{Math.cos(lat) * Math.cos(lon) * r, Math.sin(lat) * r, -Math.cos(lat) * Math.sin(lon) * r};
    }

    private static Relief relief(String texture) {
        Relief cached = CACHE.get(texture);
        if (cached != null) {
            return cached;
        }
        BufferedImage image = null;
        try (InputStream in = Minecraft.getMinecraft().getResourceManager()
                .getResource(new ResourceLocation(texture)).getInputStream()) {
            image = TextureUtil.readBufferedImage(in);
        } catch (IOException e) {
            System.err.println("[Incursion] Textura não encontrada: " + texture);
        }
        Relief relief = new Relief();
        for (int i = 0; i <= RLON; i++) {
            for (int j = 0; j <= RLAT; j++) {
                double light = 0;
                if (image != null && j > 0 && j < RLAT) {
                    int x = (i % RLON) * image.getWidth() / RLON;
                    int y = (RLAT - j) * (image.getHeight() - 1) / RLAT;
                    int c = image.getRGB(x, y);
                    light = ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 765.0;
                }
                relief.height[i][j] = 1 + 0.11 * light;
            }
        }
        for (int i = 0; i <= RLON; i++) {
            for (int j = 0; j <= RLAT; j++) {
                double[] e = point(relief.height, i + 1, j), w = point(relief.height, i - 1, j);
                double[] n = point(relief.height, i, j + 1), so = point(relief.height, i, j - 1);
                double ax = e[0] - w[0], ay = e[1] - w[1], az = e[2] - w[2];
                double bx = n[0] - so[0], by = n[1] - so[1], bz = n[2] - so[2];
                double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
                double length = Math.sqrt(x * x + y * y + z * z);
                double[] radial = point(relief.height, i, j);
                if (length < 1e-6 || j == 0 || j == RLAT) {
                    x = radial[0];
                    y = radial[1];
                    z = radial[2];
                    length = Math.sqrt(x * x + y * y + z * z);
                }
                double sign = x * radial[0] + y * radial[1] + z * radial[2] < 0 ? -1 : 1;
                relief.normals[i][j] = new double[]{sign * x / length, sign * y / length, sign * z / length};
            }
        }
        CACHE.put(texture, relief);
        return relief;
    }

    static void planet(PlanetStyle style, double cx, double cy, double cz, double r, double spin) {
        Relief relief = relief(style.texture);
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(style.texture));
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.color(1, 1, 1, 1);
        double cos = Math.cos(spin), sin = Math.sin(spin);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int j = 0; j < RLAT; j++) {
            for (int i = 0; i < RLON; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double[] p = point(relief.height, k[0], k[1]);
                    double[] n = relief.normals[k[0]][k[1]];
                    double nx = n[0] * cos + n[2] * sin, nz = -n[0] * sin + n[2] * cos;
                    double diffuse = Math.max(0, nx * -0.45 + n[1] * 0.5 + nz * 0.74);
                    float light = (float) Math.min(1, 0.18 + 0.95 * diffuse);
                    buffer.pos(cx + (p[0] * cos + p[2] * sin) * r, cy + p[1] * r, cz + (-p[0] * sin + p[2] * cos) * r)
                            .tex((double) k[0] / RLON, 1.0 - (double) k[1] / RLAT)
                            .color(light, light, light, 1F)
                            .endVertex();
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
        double outer = r * 1.14;
        for (int j = 0; j < LAT; j++) {
            for (int i = 0; i < LON; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double[] n = normal(k[0], k[1], 0);
                    double x = cx + n[0] * outer, y = cy + n[1] * outer, z = cz + n[2] * outer;
                    double vx = ex - x, vy = ey - y, vz = ez - z;
                    double facing = (n[0] * vx + n[1] * vy + n[2] * vz) / Math.sqrt(vx * vx + vy * vy + vz * vz);
                    // vale também com a câmera dentro do halo, para a atmosfera não sumir
                    float alpha = (float) Math.pow(1 - Math.abs(facing), 2) * strength;
                    double near = compress(x, y, z, limit);
                    buffer.pos(x * near, y * near, z * near).color(c[0], c[1], c[2], alpha).endVertex();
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
