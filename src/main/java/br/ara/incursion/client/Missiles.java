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

/** Desenho dos mísseis que sobem até o planeta e dos que descem dele. */
final class Missiles {
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    /** Para onde fica o planeta, em relação ao olhar do jogador (atualizado pelo céu). */
    static double[] planet;

    private static final class Flight {
        double x, y, z, tx, ty, tz;
        int kind, age, life;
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
        double[] dir = planet != null ? planet : new double[]{0.55, 0.62, -0.55};
        double length = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        double far = Math.min(220, mc.gameSettings.renderDistanceChunks * 16);
        Flight f = new Flight();
        f.kind = kind;
        double sx = x + dir[0] / length * far, sy = y + dir[1] / length * far, sz = z + dir[2] / length * far;
        boolean incoming = kind == 2;
        f.x = incoming ? sx : x;
        f.y = incoming ? sy : y;
        f.z = incoming ? sz : z;
        f.tx = incoming ? x : sx;
        f.ty = incoming ? y : sy;
        f.tz = incoming ? z : sz;
        f.life = incoming ? 140 : 100;
        FLIGHTS.add(f);
        if (!incoming) {
            mc.world.playSound(x, y, z, SoundEvents.ENTITY_FIREWORK_LAUNCH, SoundCategory.BLOCKS, 4F, 0.6F, false);
        }
    }

    private static double[] position(Flight f, double age) {
        double p = Math.max(0, Math.min(1, age / f.life));
        // o nosso sai devagar e acelera; um arco leve dá profundidade
        double eased = f.kind == 2 ? p : p * p * 0.7 + p * 0.3;
        return new double[]{f.x + (f.tx - f.x) * eased, f.y + (f.ty - f.y) * eased + Math.sin(Math.PI * eased) * 14,
                f.z + (f.tz - f.z) * eased};
    }

    static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            double[] p = position(f, ++f.age);
            mc.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, true, p[0], p[1], p[2], 0, 0, 0);
            mc.world.spawnParticle(EnumParticleTypes.FLAME, true, p[0], p[1], p[2], 0, 0, 0);
            if (f.age >= f.life) {
                it.remove();
                if (f.kind != 2) {
                    mc.world.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, true, p[0], p[1], p[2], 0, 0, 0);
                    mc.world.playSound(mc.player.posX, mc.player.posY, mc.player.posZ,
                            SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 0.6F, 0.6F, false);
                }
            }
        }
    }

    /** Coordenadas do mundo menos (cx, cy, cz), a origem do desenho. */
    static void render(double cx, double cy, double cz, float partialTicks) {
        if (FLIGHTS.isEmpty()) {
            return;
        }
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Flight f : FLIGHTS) {
            double[] a = position(f, f.age + partialTicks - 1), b = position(f, f.age + partialTicks);
            double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
            dx /= len;
            dy /= len;
            dz /= len;
            double ul = Math.sqrt(dx * dx + dz * dz) + 1e-6, ux = -dz / ul, uz = dx / ul;
            double vx = dy * uz, vy = dz * ux - dx * uz, vz = -dy * ux;
            float[] body = f.kind == 0 ? new float[]{0.82F, 0.84F, 0.87F} : f.kind == 1
                    ? new float[]{0.9F, 0.74F, 0.28F} : new float[]{0.35F, 0.3F, 0.32F};
            float[] nose = f.kind == 1 ? new float[]{0.25F, 0.55F, 1F} : new float[]{0.8F, 0.18F, 0.14F};
            for (int side = 0; side < 8; side++) {
                double[][] ring = new double[2][];
                for (int e = 0; e < 2; e++) {
                    double angle = Math.PI * 2 * (side + e) / 8;
                    double c = Math.cos(angle) * 0.45, s = Math.sin(angle) * 0.45;
                    ring[e] = new double[]{ux * c + vx * s, vy * s, uz * c + vz * s};
                }
                float shade = 0.55F + 0.06F * side;
                double x = b[0] - cx, y = b[1] - cy, z = b[2] - cz;
                // corpo
                for (double[] q : new double[][]{{-1.6, 0}, {1.2, 0}, {1.2, 1}, {-1.6, 1}}) {
                    double[] r = ring[(int) q[1]];
                    buffer.pos(x + dx * q[0] + r[0], y + dy * q[0] + r[1], z + dz * q[0] + r[2])
                            .color(body[0] * shade, body[1] * shade, body[2] * shade, 1F).endVertex();
                }
                // bico
                for (double[] q : new double[][]{{1.2, 0, 1}, {2.4, 0, 0}, {2.4, 1, 0}, {1.2, 1, 1}}) {
                    double[] r = ring[(int) q[1]];
                    buffer.pos(x + dx * q[0] + r[0] * q[2], y + dy * q[0] + r[1] * q[2], z + dz * q[0] + r[2] * q[2])
                            .color(nose[0] * shade, nose[1] * shade, nose[2] * shade, 1F).endVertex();
                }
            }
        }
        tess.draw();
        for (Flight f : FLIGHTS) {
            double[] p = position(f, f.age + partialTicks - 1.6);
            PlanetMesh.glow(p[0] - cx, p[1] - cy, p[2] - cz, 0.7, new float[]{1F, 0.6F, 0.15F}, 0.6F);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }
}
