package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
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

/** Visão do espaço: os planetas já colidindo, a explosão e o nascimento do Mundo Bélico. */
public class CinematicScreen extends GuiScreen {
    static final double EXPLODE = 0.18, GATHER = 0.5;
    private static final double R = 16;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        // a cena não pode ser fechada com ESC
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        IncursionState s = ClientIncursion.state;
        if (s.phase != IncursionState.Phase.CINEMATIC || s.visual == null || s.cinematicTicks <= 0) {
            return;
        }
        double t = Math.min(1, (s.elapsedTicks + partialTicks) / s.cinematicTicks);
        drawRect(0, 0, width, height, 0xFF020008);
        scene(s, t);

        double title = Math.min(1, (t - 0.78) / 0.08);
        if (title > 0.05) {
            GlStateManager.enableBlend();
            GlStateManager.pushMatrix();
            GlStateManager.translate(width / 2F, height * 0.13F, 0);
            GlStateManager.scale(3.5F, 3.5F, 1);
            drawCenteredString(fontRenderer, "Mundo Bélico", 0, 0, (int) (title * 255) << 24 | 0xFFFFFF);
            GlStateManager.popMatrix();
        }
        // clarão na entrada, na explosão e na saída
        white(1 - t / 0.05);
        white(1 - Math.abs(t - EXPLODE) / 0.04);
        white((t - 0.94) / 0.06);
    }

    private void white(double alpha) {
        int a = (int) (Math.max(0, Math.min(1, alpha)) * 255);
        if (a > 3) {
            drawRect(0, 0, width, height, a << 24 | 0xFFF4E0);
        }
    }

    private void scene(IncursionState s, double t) {
        VisualSettings v = s.visual;
        double burst = Math.max(0, Math.min(1, (t - EXPLODE) / 0.4));
        double gather = Math.max(0, Math.min(1, (t - GATHER) / 0.3));
        double angle = Math.toRadians(-25 + 45 * t);
        double camera = 95 + 25 * burst - 35 * gather;
        double ex = Math.sin(angle) * camera, ey = 14, ez = Math.cos(angle) * camera;
        double shake = t < GATHER ? 0.5 * v.cameraShake : 0;
        double time = t * s.cinematicTicks;

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective(55, (float) mc.displayWidth / Math.max(1, mc.displayHeight), 0.5F, 2000F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluLookAt((float) (ex + Math.sin(time * 2.1) * shake), (float) (ey + Math.sin(time * 2.9) * shake),
                (float) ez, 0, 0, 0, 0, 1, 0);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();
        stars();

        float[] mine = {1F, 1F, 1F};
        float[] c = PlanetMesh.rgb(s.styleB.atmosphereColor);
        float[] theirs = {0.55F + 0.45F * c[0], 0.55F + 0.45F * c[1], 0.55F + 0.45F * c[2]};
        float[] fire = PlanetMesh.rgb(v.explosionColor);

        if (burst < 1 && gather < 0.5) {
            // já começam atravessados um no outro
            double d = R * (0.85 - 0.3 * Math.min(1, t / EXPLODE));
            VoxelPlanet.render(mine, null, -d, 0, 0, R, 0, burst, 1);
            VoxelPlanet.render(theirs, null, d, 0, 0, R, 180, burst, 1);
            if (burst == 0) {
                PlanetStyle own = s.styleA;
                PlanetMesh.atmosphere(own, -d, 0, 0, R * 1.12, ex, ey, ez, 0.6F);
                PlanetMesh.atmosphere(s.styleB, d, 0, 0, R * 1.12, ex, ey, ez, 0.6F);
                PlanetMesh.glow(0, 0, 0, 5 + 6 * t / EXPLODE, fire, 0.35F);
            }
        }
        if (burst > 0) {
            float fade = (float) Math.max(0, 1 - burst * 1.1);
            double grow = 1 - Math.pow(1 - burst, 3);
            if (fade > 0) {
                PlanetMesh.glow(0, 0, 0, 6 + 26 * grow, new float[]{1F, 0.95F, 0.8F}, 0.5F * fade);
                PlanetMesh.glow(0, 0, 0, 10 + 45 * grow, fire, 0.25F * fade);
                ring(fire, 100 * grow, fade);
            }
        }
        if (gather > 0) {
            // pedaços dos dois mundos são puxados e formam o novo planeta
            float[] war = {0.75F, 0.85F, 1F};
            float[] ash = {0.6F, 0.55F, 0.6F};
            double radius = R * 1.4;
            VoxelPlanet.render(war, ash, 0, 0, 0, radius, (float) (time * 0.4), 0, gather);
            if (gather < 1) {
                PlanetMesh.glow(0, 0, 0, radius * (0.4 + 0.5 * gather), fire, (float) (0.3 * (1 - gather)));
            } else {
                PlanetStyle glow = new PlanetStyle();
                glow.atmosphereColor = "#3388FF";
                PlanetMesh.atmosphere(glow, 0, 0, 0, radius * 1.12, ex, ey, ez, 0.8F);
            }
        }

        GlStateManager.disableDepth();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    private void ring(float[] color, double radius, float alpha) {
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 96; i++) {
            double a = Math.PI * 2 * i / 96;
            for (int edge = 0; edge < 2; edge++) {
                double r = radius * (edge == 0 ? 0.75 : 1);
                buffer.pos(Math.cos(a) * r, 0, Math.sin(a) * r)
                        .color(color[0], color[1], color[2], edge == 0 ? 0F : alpha).endVertex();
            }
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
        for (int i = 0; i < 1000; i++) {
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
