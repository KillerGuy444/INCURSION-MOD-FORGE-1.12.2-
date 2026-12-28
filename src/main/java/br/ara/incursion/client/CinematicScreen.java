package br.ara.incursion.client;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import java.util.Random;

/**
 * Cena cinematográfica própria: câmera virtual, dois planetas, impacto, onda de choque,
 * destroços e clarão. Como é uma tela, o jogador não se move nem interage.
 */
public class CinematicScreen extends GuiScreen {
    private static final double IMPACT = 0.6;
    private static final double RADIUS = 10;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        // ESC e demais teclas são ignorados durante a cena
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        IncursionState s = ClientIncursion.state;
        if (s.phase == IncursionState.Phase.OUTRO) {
            float alpha = ClientIncursion.outroTicks / (float) ClientIncursion.OUTRO_LENGTH;
            fill(0xFFF4E0, Math.min(1, alpha * 1.5F));
            return;
        }
        if (s.visual == null || s.cinematicTicks <= 0) {
            return;
        }
        double t = Math.min(1, (s.elapsedTicks + partialTicks) / s.cinematicTicks);
        drawRect(0, 0, width, height, 0xFF020008);
        drawScene(s, t);

        if (t < IMPACT) {
            int bar = height / 9;
            drawRect(0, 0, width, bar, 0xFF000000);
            drawRect(0, height - bar, width, height, 0xFF000000);
            drawCenteredString(fontRenderer, s.codeA + " (seu mundo)   ×   " + s.codeB, width / 2, height - bar / 2 - 4, 0xFFFFFF);
        }
        float flash = (float) Math.max(0, 1 - Math.abs(t - IMPACT) / 0.045);
        fill(0xFFFFFF, flash);
        fill(0xFFF4E0, (float) Math.max(0, (t - 0.86) / 0.14));
    }

    private void fill(int rgb, float alpha) {
        int a = (int) (Math.min(1, alpha) * 255);
        if (a > 3) {
            drawRect(0, 0, width, height, a << 24 | rgb);
        }
    }

    private void drawScene(IncursionState s, double t) {
        VisualSettings v = s.visual;
        double after = Math.max(0, (t - IMPACT) / (1 - IMPACT));

        // distância do centro de cada planeta ao ponto de impacto
        double d;
        if (t < 0.35) {
            d = 34 - 8 * (t / 0.35);
        } else if (t < IMPACT) {
            double k = (t - 0.35) / (IMPACT - 0.35);
            d = 26 - 18 * k * k * k;
        } else {
            d = 8 - 3 * Math.min(1, after * 4);
        }

        double orbit = Math.toRadians(-32 + 52 * t);
        double camDistance = t < IMPACT ? 82 - 30 * (t / IMPACT) : 52 + 55 * Math.sqrt(after);
        double ex = Math.sin(orbit) * camDistance;
        double ey = 12 - 6 * t;
        double ez = Math.cos(orbit) * camDistance;
        double shake = (t < IMPACT ? 0.25 * t : 2.2 * (1 - after)) * v.cameraShake;
        double time = t * s.cinematicTicks;

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective(55, (float) mc.displayWidth / Math.max(1, mc.displayHeight), 0.5F, 2000F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluLookAt((float) (ex + Math.sin(time * 2.7) * shake), (float) (ey + Math.sin(time * 3.9) * shake),
                (float) ez, 0, 0, 0, 0, 1, 0);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();

        stars();

        double shatter = after * 2.2;
        double ra = RADIUS * s.styleA.sizeMultiplier, rb = RADIUS * s.styleB.sizeMultiplier;
        // o seu mundo (A) fica parado; só o invasor (B) avança até ele
        double gap = 2 * (d - RADIUS);
        double ax = -ra, bx = rb + gap;
        PlanetMesh.planet(s.styleA, ax, 0, 0, ra, time * 0.01 * s.styleA.rotationSpeed, shatter);
        PlanetMesh.planet(s.styleB, bx, 0, 0, rb, -time * 0.01 * s.styleB.rotationSpeed, shatter);
        if (after == 0) {
            PlanetMesh.atmosphere(s.styleA, ax, 0, 0, ra, ex, ey, ez, 1F);
            PlanetMesh.atmosphere(s.styleB, bx, 0, 0, rb, ex, ey, ez, 1F);
        }
        // energia acumulando no ponto de contato
        float[] fire = PlanetMesh.rgb(v.explosionColor);
        if (t > 0.5 && after == 0) {
            double k = (t - 0.5) / (IMPACT - 0.5);
            PlanetMesh.glow(0, 0, 0, 1 + 3 * k, fire, (float) (0.6 * k));
        }
        if (after > 0) {
            explosion(v, fire, after);
        }

        GlStateManager.disableDepth();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    private void explosion(VisualSettings v, float[] fire, double after) {
        float fade = (float) Math.max(0, 1 - after * 0.8);
        double grow = 1 - Math.pow(1 - after, 3);
        float[] white = {1F, 0.97F, 0.85F};
        PlanetMesh.glow(0, 0, 0, 3 + 14 * grow, white, 0.55F * fade);
        PlanetMesh.glow(0, 0, 0, 5 + 26 * grow, fire, 0.28F * fade);
        PlanetMesh.glow(0, 0, 0, 7 + 40 * grow, fire, 0.12F * fade);

        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        // duas ondas de choque: no plano do impacto e no plano equatorial
        for (int plane = 0; plane < 2; plane++) {
            double radius = (plane == 0 ? 90 : 65) * grow;
            buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i <= 96; i++) {
                double a = Math.PI * 2 * i / 96;
                for (int edge = 0; edge < 2; edge++) {
                    double r = radius * (edge == 0 ? 0.78 : 1);
                    double c = Math.cos(a) * r, sn = Math.sin(a) * r;
                    buffer.pos(plane == 0 ? 0 : c, plane == 0 ? c : 0, sn)
                            .color(fire[0], fire[1], fire[2], edge == 0 ? 0F : fade).endVertex();
                }
            }
            tess.draw();
        }
        // faíscas e destroços incandescentes
        Random random = new Random(21);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        int count = Math.max(0, Math.min(5000, v.explosionParticles));
        for (int i = 0; i < count; i++) {
            double x = random.nextGaussian(), y = random.nextGaussian(), z = random.nextGaussian();
            double len = Math.sqrt(x * x + y * y + z * z) + 1e-6;
            double speed = (12 + random.nextDouble() * 75) * grow / len;
            double size = 0.1 + random.nextDouble() * 0.45;
            float g = 0.4F + random.nextFloat() * 0.6F;
            x *= speed;
            y *= speed;
            z *= speed;
            buffer.pos(x - size, y, z).color(1F, g, 0.3F, fade).endVertex();
            buffer.pos(x, y - size, z).color(1F, g, 0.3F, fade).endVertex();
            buffer.pos(x + size, y, z).color(1F, g, 0.3F, fade).endVertex();
            buffer.pos(x, y + size, z).color(1F, g, 0.3F, fade).endVertex();
        }
        tess.draw();
        PlanetMesh.restore();
    }

    private void stars() {
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        Random random = new Random(4);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 1200; i++) {
            double x = random.nextGaussian(), y = random.nextGaussian(), z = random.nextGaussian();
            double k = 600 / (Math.sqrt(x * x + y * y + z * z) + 1e-6);
            double size = 0.4 + random.nextDouble();
            x *= k;
            y *= k;
            z *= k;
            buffer.pos(x - size, y, z).color(1F, 1F, 1F, 0.8F).endVertex();
            buffer.pos(x, y - size, z).color(1F, 1F, 1F, 0.8F).endVertex();
            buffer.pos(x + size, y, z).color(1F, 1F, 1F, 0.8F).endVertex();
            buffer.pos(x, y + size, z).color(1F, 1F, 1F, 0.8F).endVertex();
        }
        tess.draw();
        PlanetMesh.restore();
    }
}
