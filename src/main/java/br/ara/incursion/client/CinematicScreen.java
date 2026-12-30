package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import java.util.Random;

/** Espaço: os planetas se esmagam no ponto de contato, se partem e formam o Mundo Bélico. */
public class CinematicScreen extends GuiScreen {
    static final double CONTACT = 0.1, EXPLODE = 0.4, GATHER = 0.52;
    /** quando os blocos terminam de se juntar e quando o mundo vira realista */
    private static final double BUILT = 0.72, REAL = 0.8;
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
        double clock = s.elapsedTicks + partialTicks;
        if (clock < PlanetPath.INTRO) {
            // corte de cena
            drawRect(0, 0, width, height, 0xFF000000);
            return;
        }
        double t = Math.min(1, (clock - PlanetPath.INTRO) / (s.cinematicTicks - PlanetPath.INTRO));
        drawRect(0, 0, width, height, 0xFF020008);
        scene(s, t);

        double title = Math.min(1, (t - 0.82) / 0.08);
        if (title > 0.05) {
            GlStateManager.enableBlend();
            GlStateManager.pushMatrix();
            GlStateManager.translate(width / 2F, height * 0.13F, 0);
            GlStateManager.scale(3.5F, 3.5F, 1);
            drawCenteredString(fontRenderer, "Mundo Bélico", 0, 0, (int) (title * 255) << 24 | 0xFFFFFF);
            GlStateManager.popMatrix();
        }
        white(1 - Math.abs(t - EXPLODE - 0.03) / 0.04);
        white(1 - Math.abs(t - REAL) / 0.025);
        white((t - 0.95) / 0.05);
    }

    private void white(double alpha) {
        int a = (int) (Math.max(0, Math.min(1, alpha)) * 255);
        if (a > 3) {
            drawRect(0, 0, width, height, a << 24 | 0xFFF4E0);
        }
    }

    private void scene(IncursionState s, double t) {
        VisualSettings v = s.visual;
        double hit = Math.max(0, Math.min(1, (t - CONTACT) / (EXPLODE - CONTACT)));
        double burst = Math.max(0, Math.min(1, (t - EXPLODE) / 0.16));
        double gather = Math.max(0, Math.min(1, (t - GATHER) / (BUILT - GATHER)));
        double angle = Math.toRadians(-22 + 40 * t);
        double camera = 82 + 40 * burst - 40 * gather;
        double ex = Math.sin(angle) * camera, ey = 12, ez = Math.cos(angle) * camera;
        double shake = (hit > 0 && t < GATHER ? 0.2 + 0.5 * hit : 0) * v.cameraShake;
        double time = t * (s.cinematicTicks - PlanetPath.INTRO);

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
        float[] fire = PlanetMesh.rgb(v.explosionColor);
        PlanetStyle mine = s.styleA;
        PlanetStyle theirs = ClientIncursion.invader(s);
        PlanetStyle war = new PlanetStyle("belico", "#3388FF");
        String blocks = RealPlanet.surface(war).toString();

        if (burst == 0 && gather == 0) {
            // distância: aproxima até encostar e depois um afunda no outro, cada vez mais devagar
            double d = t < CONTACT ? R + 9 * (1 - t / CONTACT) : R * (1 - 0.48 * (1 - (1 - hit) * (1 - hit)));
            planet(mine, -d, 0, R, ex, ey, ez, time, hit > 0 ? 1 : 0);
            planet(theirs, d, 0, R, ex, ey, ez, time, hit > 0 ? -1 : 0);
            if (hit > 0) {
                ejecta(fire, hit, 0, d);
            }
        } else if (gather == 0) {
            // a explosão é toda em blocos
            BlockPlanet.explode(blocks, -R * 0.52, R, burst, -1);
            BlockPlanet.explode(blocks, R * 0.52, R, burst, 1);
        }
        if (burst > 0) {
            float fade = (float) Math.max(0, 1 - burst * 1.15);
            double grow = 1 - Math.pow(1 - burst, 3);
            if (fade > 0) {
                PlanetMesh.glow(0, 0, 0, 6 + 24 * grow, new float[]{1F, 0.95F, 0.8F}, 0.45F * fade);
                PlanetMesh.glow(0, 0, 0, 10 + 42 * grow, fire, 0.2F * fade);
            }
        }
        if (gather > 0) {
            double radius = R * 1.4;
            // primeiro em blocos; depois de um instante, o mundo aparece realista
            float spin = (float) (Math.max(0, t - GATHER) * 70);
            if (t < REAL) {
                GlStateManager.pushMatrix();
                GlStateManager.rotate(spin, 0, 1, 0);
                // o impulso da explosão vai freando aos poucos, sem parar de repente
                double start = (GATHER - EXPLODE) / 0.16;
                double drift = start + 0.25 * (1 - Math.exp(-((t - EXPLODE) / 0.16 - start) / 0.25));
                BlockPlanet.assemble(blocks, R * 0.52, R, drift, radius, gather);
                GlStateManager.popMatrix();
            } else {
                planet(new PlanetStyle("guerra", "#3388FF"), 0, 0, radius, ex, ey, ez,
                        (Math.toRadians(spin) - radius * 0.01) / 0.002, 0);
            }
        }

        GlStateManager.disableDepth();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    /** @param squash 1 ou -1 esmaga o planeta contra o plano de contato; 0 não deforma */
    private void planet(PlanetStyle style, double x, double y, double radius, double ex, double ey, double ez,
                        double time, int squash) {
        RealPlanet.Draw d = new RealPlanet.Draw();
        d.style = style;
        d.x = x - ex;
        d.y = y - ey;
        d.z = -ez;
        d.radius = radius;
        d.spin = time * 0.002 + (squash < 0 ? 2.5 : 0) + radius * 0.01;
        d.squash = squash;
        d.planeX = -ex;
        GlStateManager.pushMatrix();
        GlStateManager.translate(ex, ey, ez);
        RealPlanet.draw(d, time);
        GlStateManager.popMatrix();
    }

    /** Magma e rocha jorrando em anel a partir da zona de contato. */
    private void ejecta(float[] fire, double hit, double burst, double d) {
        double contact = Math.sqrt(Math.max(1, R * R - d * d));
        float fade = (float) Math.max(0, 1 - burst * 1.3);
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        Random random = new Random(21);
        for (int i = 0; i < 2600; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double age = (hit * 3 + random.nextDouble()) % 1;
            double reach = contact + age * (4 + 22 * random.nextDouble()) * Math.min(1, hit * 2) + burst * 40;
            double x = random.nextGaussian() * (0.5 + age * 4);
            double y = Math.sin(a) * reach, z = Math.cos(a) * reach;
            double size = 0.08 + random.nextDouble() * 0.3 * (1 - age);
            float g = (float) (0.75 - 0.55 * age);
            float alpha = (float) (1 - age) * fade;
            buffer.pos(x - size, y, z).color(1F, g, 0.15F, alpha).endVertex();
            buffer.pos(x, y - size, z).color(1F, g, 0.15F, alpha).endVertex();
            buffer.pos(x + size, y, z).color(1F, g, 0.15F, alpha).endVertex();
            buffer.pos(x, y + size, z).color(1F, g, 0.15F, alpha).endVertex();
        }
        tess.draw();
        // costura incandescente onde as crostas se rasgam
        buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 96; i++) {
            double a = Math.PI * 2 * i / 96;
            for (int e = 0; e < 2; e++) {
                double r = contact * (e == 0 ? 0.92 : 1.18);
                buffer.pos(0, Math.sin(a) * r, Math.cos(a) * r)
                        .color(fire[0], fire[1], fire[2], e == 0 ? fade : 0F).endVertex();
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
