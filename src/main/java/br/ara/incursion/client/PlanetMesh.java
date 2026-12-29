package br.ara.incursion.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Utilidades de desenho do céu. */
final class PlanetMesh {
    private PlanetMesh() {}

    static float[] rgb(String hex) {
        try {
            int c = Integer.parseInt(hex.replace("#", ""), 16);
            return new float[]{(c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F};
        } catch (RuntimeException e) {
            return new float[]{1, 1, 1};
        }
    }

    /** Aproxima pontos distantes ao longo da linha de visão: mesma posição na tela, sem corte. */
    static double compress(double x, double y, double z, double max) {
        double d = Math.sqrt(x * x + y * y + z * z);
        double near = max * 0.6;
        return max <= 0 || d <= near ? 1 : (near + (max - near) * (1 - near / d)) / d;
    }

    static void glow(double cx, double cy, double cz, double r, float[] c, float alpha) {
        additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int j = 0; j < 16; j++) {
            for (int i = 0; i < 32; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double lat = Math.PI * k[1] / 16 - Math.PI / 2, lon = Math.PI * 2 * k[0] / 32;
                    buffer.pos(cx + Math.cos(lat) * Math.cos(lon) * r, cy + Math.sin(lat) * r,
                            cz + Math.cos(lat) * Math.sin(lon) * r).color(c[0], c[1], c[2], alpha).endVertex();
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
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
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
