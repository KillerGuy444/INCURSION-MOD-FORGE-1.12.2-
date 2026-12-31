package br.ara.incursion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Mísseis voando até a superfície do planeta e a explosão nele. */
final class Missiles {
    private static final int FLIGHT = 100, BLAST = 70;
    private static final Random RANDOM = new Random();
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    /** {x, y, z, raio} do planeta como desenhado, relativo aos olhos (atualizado pelo céu). */
    static double[] planet;

    private static final class Flight {
        double x, y, z;
        /** ponto do planeta atingido, em raios, no plano de frente para quem olha */
        double offsetA, offsetB;
        int kind, age;
    }

    private Missiles() {}

    static void clear() {
        FLIGHTS.clear();
        planet = null;
    }

    static void add(int x, int y, int z, int kind) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        Flight f = new Flight();
        f.x = x;
        f.y = y;
        f.z = z;
        f.kind = kind;
        f.offsetA = (RANDOM.nextDouble() - 0.5) * 1.1;
        f.offsetB = (RANDOM.nextDouble() - 0.5) * 1.1;
        FLIGHTS.add(f);
        mc.world.playSound(x, y, z, SoundEvents.ENTITY_FIREWORK_LAUNCH, SoundCategory.BLOCKS, 4F, 0.6F, false);
    }

    static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            f.age++;
            if (f.age < 30) {
                // fumaça na decolagem
                mc.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, true, f.x, f.y + f.age * f.age * 0.02, f.z,
                        0, 0, 0);
            }
            if (f.age == FLIGHT && mc.player != null) {
                mc.world.playSound(mc.player.posX, mc.player.posY, mc.player.posZ,
                        SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 1.2F, 0.6F, false);
                mc.world.playSound(mc.player.posX, mc.player.posY, mc.player.posZ,
                        SoundEvents.ENTITY_FIREWORK_LARGE_BLAST, SoundCategory.BLOCKS, 2F, 0.7F, false);
            }
            if (f.age > FLIGHT + BLAST) {
                it.remove();
            }
        }
    }

    /** Ponto de impacto na face visível do planeta, relativo aos olhos; o 4º valor é o tamanho da explosão. */
    private static double[] target(Flight f) {
        double[] p = planet != null ? planet : new double[]{120, 135, -120, 30};
        double d = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]) + 1e-6;
        double ax = p[0] / d, ay = p[1] / d, az = p[2] / d;
        double ul = Math.sqrt(ax * ax + az * az) + 1e-6, ux = -az / ul, uz = ax / ul;
        double vx = ay * uz, vy = az * ux - ax * uz, vz = -ay * ux;
        double depth = Math.sqrt(Math.max(0, 1 - f.offsetA * f.offsetA - f.offsetB * f.offsetB)) * 1.08;
        double r = p[3];
        return new double[]{p[0] + r * (ux * f.offsetA + vx * f.offsetB - ax * depth),
                p[1] + r * (vy * f.offsetB - ay * depth),
                p[2] + r * (uz * f.offsetA + vz * f.offsetB - az * depth), Math.max(r * 0.2, d * 0.025)};
    }

    /** (0,0,0) são os olhos de quem olha; (cx, cy, cz) é essa posição no mundo. */
    static void render(double cx, double cy, double cz, float partialTicks) {
        for (Flight f : FLIGHTS) {
            double[] hit = target(f);
            double age = f.age + partialTicks;
            if (age < FLIGHT) {
                double p = age / FLIGHT, eased = p * p * 0.75 + p * 0.25;
                double sx = f.x - cx, sy = f.y - cy, sz = f.z - cz;
                double x = sx + (hit[0] - sx) * eased, y = sy + (hit[1] - sy) * eased;
                double z = sz + (hit[2] - sz) * eased;
                // começa subindo na vertical e vira para o planeta
                double lift = Math.sin(Math.PI * eased) * 25;
                body(x, y + lift, z, (hit[0] - sx) * p * 2, (hit[1] - sy) * p * 2 + 40 * (1 - p),
                        (hit[2] - sz) * p * 2, 1 + eased * 1.5, f.kind);
            } else {
                blast(hit, (age - FLIGHT) / BLAST);
            }
        }
    }

    /** Míssil: corpo de 6 lados, ogiva e 4 aletas. */
    private static void body(double x, double y, double z, double dx, double dy, double dz, double size, int kind) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
        dx /= len;
        dy /= len;
        dz /= len;
        double ul = Math.sqrt(dx * dx + dz * dz) + 1e-6, ux = -dz / ul, uz = dx / ul;
        if (ul < 1e-4) {
            ux = 1;
            uz = 0;
        }
        double vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux;
        float[] metal = kind == 0 ? new float[]{0.85F, 0.87F, 0.9F} : new float[]{0.9F, 0.74F, 0.28F};
        float[] tip = kind == 0 ? new float[]{0.82F, 0.18F, 0.14F} : new float[]{0.25F, 0.55F, 1F};
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        // {posição no eixo, raio, índice do lado}
        double[][][] parts = {{{-1.6, 0.4, 0}, {1.2, 0.4, 0}, {1.2, 0.4, 1}, {-1.6, 0.4, 1}},
                {{1.2, 0.4, 0}, {2.5, 0, 0}, {2.5, 0, 1}, {1.2, 0.4, 1}}};
        for (int side = 0; side < 6; side++) {
            for (int part = 0; part < 2; part++) {
                float[] c = part == 0 ? metal : tip;
                float shade = 0.6F + 0.08F * side;
                for (double[] q : parts[part]) {
                    double a = Math.PI * 2 * (side + q[2]) / 6, co = Math.cos(a) * q[1], si = Math.sin(a) * q[1];
                    buffer.pos(x + size * (dx * q[0] + ux * co + vx * si), y + size * (dy * q[0] + vy * si),
                            z + size * (dz * q[0] + uz * co + vz * si))
                            .color(c[0] * shade, c[1] * shade, c[2] * shade, 1F).endVertex();
                }
            }
        }
        for (int fin = 0; fin < 4; fin++) {
            double a = Math.PI / 2 * fin, co = Math.cos(a), si = Math.sin(a);
            for (double[] q : new double[][]{{-1.6, 0.4}, {-1.7, 1.1}, {-1.1, 1.0}, {-0.5, 0.4}}) {
                buffer.pos(x + size * (dx * q[0] + (ux * co + vx * si) * q[1]),
                        y + size * (dy * q[0] + vy * si * q[1]), z + size * (dz * q[0] + (uz * co + vz * si) * q[1]))
                        .color(tip[0], tip[1], tip[2], 1F).endVertex();
            }
        }
        tess.draw();
        PlanetMesh.glow(x - dx * 2 * size, y - dy * 2 * size, z - dz * 2 * size, 0.55 * size,
                new float[]{1F, 0.6F, 0.15F}, 0.7F);
    }

    /** Bola de fogo, onda de choque, faíscas e névoa. t vai de 0 a 1. */
    private static void blast(double[] hit, double t) {
        double x = hit[0], y = hit[1], z = hit[2], size = hit[3];
        double grow = 1 - Math.pow(1 - Math.min(1, t * 1.8), 3);
        float fade = (float) Math.max(0, 1 - t * 1.6);
        if (fade > 0) {
            PlanetMesh.glow(x, y, z, size * (0.3 + grow), new float[]{1F, 0.5F, 0.1F}, 0.6F * fade);
            PlanetMesh.glow(x, y, z, size * (0.15 + grow * 0.5), new float[]{1F, 0.95F, 0.7F}, 0.9F * fade);
        }
        double d = Math.sqrt(x * x + y * y + z * z) + 1e-6, ax = x / d, ay = y / d, az = z / d;
        double ul = Math.sqrt(ax * ax + az * az) + 1e-6, ux = -az / ul, uz = ax / ul;
        double vx = ay * uz, vy = az * ux - ax * uz, vz = -ay * ux;
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 32; i++) {
            double a = Math.PI * 2 * i / 32;
            for (int e = 0; e < 2; e++) {
                double r = size * (0.4 + 2.2 * grow) * (e == 0 ? 0.75 : 1);
                double co = Math.cos(a) * r, si = Math.sin(a) * r;
                buffer.pos(x + ux * co + vx * si, y + vy * si, z + uz * co + vz * si)
                        .color(1F, 0.75F, 0.35F, e == 0 ? 0F : fade).endVertex();
            }
        }
        tess.draw();
        // névoa: nuvens cinzentas que crescem e somem
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        Random random = new Random(5);
        float smoke = (float) (Math.min(1, t * 4) * (1 - t)) * 0.55F;
        for (int puff = 0; puff < 14; puff++) {
            double a = random.nextDouble() * Math.PI * 2, spread = size * random.nextDouble() * (0.4 + 1.4 * t);
            double px = x + (ux * Math.cos(a) + vx * Math.sin(a)) * spread, py = y + vy * Math.sin(a) * spread;
            double pz = z + (uz * Math.cos(a) + vz * Math.sin(a)) * spread;
            double r = size * (0.35 + random.nextDouble() * 0.4) * (0.5 + t);
            float gray = 0.4F + random.nextFloat() * 0.25F;
            buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
            buffer.pos(px, py, pz).color(gray, gray, gray, smoke).endVertex();
            for (int i = 0; i <= 12; i++) {
                double b = Math.PI * 2 * i / 12, co = Math.cos(b) * r, si = Math.sin(b) * r;
                buffer.pos(px + ux * co + vx * si, py + vy * si, pz + uz * co + vz * si)
                        .color(gray, gray, gray, 0F).endVertex();
            }
            tess.draw();
        }
        PlanetMesh.restore();
    }
}
