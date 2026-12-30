package br.ara.incursion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Planeta feito de cubos, usado na explosão e na reconstrução. */
final class BlockPlanet {
    private static final int N = 12;
    private static final Map<String, List<Cube>> CACHE = new HashMap<>();
    /** vértices das 6 faces de um cubo de -1 a 1 e a luz de cada face */
    private static final int[][] FACES = {
            {-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1}, {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1},
            {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1}, {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1},
            {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1}, {-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1}};
    private static final float[] SHADE = {1F, 0.45F, 0.8F, 0.6F, 0.7F, 0.55F};

    private static final class Cube {
        double x, y, z;
        TextureAtlasSprite sprite;
        float r, g, b;
        float speed, rx, ry, rz;
    }

    private BlockPlanet() {}

    static void clear() {
        CACHE.clear();
    }

    private static List<Cube> cubes(String texture) {
        List<Cube> list = CACHE.get(texture);
        if (list != null) {
            return list;
        }
        Minecraft mc = Minecraft.getMinecraft();
        BufferedImage image = null;
        try (InputStream in = mc.getResourceManager().getResource(new ResourceLocation(texture)).getInputStream()) {
            image = TextureUtil.readBufferedImage(in);
        } catch (IOException e) {
            System.err.println("[Incursion] Textura não encontrada: " + texture);
        }
        list = new ArrayList<>();
        Random random = new Random(texture.hashCode());
        for (int x = -N; x < N; x++) {
            for (int y = -N; y < N; y++) {
                for (int z = -N; z < N; z++) {
                    double cx = x + 0.5, cy = y + 0.5, cz = z + 0.5;
                    double r = Math.sqrt(cx * cx + cy * cy + cz * cz);
                    if (r > N || r < N - 1.25) {
                        continue;
                    }
                    int color = 0x808080;
                    if (image != null) {
                        double u = (Math.atan2(-cz, cx) / (Math.PI * 2) + 1) % 1;
                        double v = 0.5 - Math.asin(cy / r) / Math.PI;
                        color = image.getRGB((int) (u * (image.getWidth() - 1)), (int) (v * (image.getHeight() - 1)));
                    }
                    Cube c = new Cube();
                    c.x = cx;
                    c.y = cy;
                    c.z = cz;
                    if (texture.contains("belico") && r >= N - 1.1) {
                        paintWar(c, color);
                    } else {
                        paint(c, color, r < N - 1.1, random);
                    }
                    c.speed = 0.4F + random.nextFloat() * 1.4F;
                    c.rx = random.nextFloat() - 0.5F;
                    c.ry = random.nextFloat() - 0.5F;
                    c.rz = random.nextFloat() - 0.5F;
                    list.add(c);
                }
            }
        }
        CACHE.put(texture, list);
        return list;
    }

    /** Escolhe o bloco do Minecraft que combina com a cor daquele ponto do planeta. */
    private static void paint(Cube c, int color, boolean inside, Random random) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        String name;
        float tr = 1, tg = 1, tb = 1;
        if (inside) {
            name = random.nextInt(4) == 0 ? "magma" : "stone";
        } else if (r > 205 && g > 210 && b > 215) {
            name = "snow";
        } else if (b > r + 30 && b > g) {
            name = "water_still";
            tr = Math.min(1, r / 150F);
            tg = Math.min(1, g / 150F);
            tb = Math.min(1, b / 170F);
        } else if (r > 180 && g > 160 && b < 175) {
            name = "sand";
        } else if (g > r && g >= b) {
            name = "grass_top";
            tr = Math.min(1, r / 140F);
            tg = Math.min(1, g / 140F);
            tb = Math.min(1, b / 140F);
        } else if (r > 170 && g < 140) {
            name = "magma";
        } else {
            name = r > b + 15 ? "dirt" : "stone";
        }
        c.sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite("minecraft:blocks/" + name);
        c.r = tr;
        c.g = tg;
        c.b = tb;
    }

    /** Blocos do Mundo Bélico: {textura, cor de referência, tom aplicado}. */
    private static final Object[][] WAR = {
            {"grass_top", 0x5AA03C, 0x73C04E}, {"sand", 0xDBCFA3, 0xFFFFFF}, {"snow", 0xF0FAFA, 0xFFFFFF},
            {"red_sand", 0xA95821, 0xFFFFFF}, {"mycelium_top", 0x6F6369, 0xFFFFFF},
            {"netherrack", 0x6F3634, 0xFFFFFF}, {"ice_packed", 0x8DB4FA, 0xFFFFFF},
            {"water_still", 0x2D4BBE, 0x3F68E0}, {"grass_top", 0x2D5F28, 0x3F7A34},
            {"stone", 0x7D7D7D, 0xFFFFFF}, {"magma", 0xE66E1E, 0xFFFFFF}, {"sea_lantern", 0xAFEBE6, 0xFFFFFF}};

    private static void paintWar(Cube c, int color) {
        Object[] best = WAR[0];
        long closest = Long.MAX_VALUE;
        for (Object[] option : WAR) {
            int other = (Integer) option[1];
            long r = (color >> 16 & 255) - (other >> 16 & 255), g = (color >> 8 & 255) - (other >> 8 & 255);
            long b = (color & 255) - (other & 255);
            if (r * r + g * g + b * b < closest) {
                closest = r * r + g * g + b * b;
                best = option;
            }
        }
        int tint = (Integer) best[2];
        c.sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite("minecraft:blocks/" + best[0]);
        c.r = (tint >> 16 & 255) / 255F;
        c.g = (tint >> 8 & 255) / 255F;
        c.b = (tint & 255) / 255F;
    }

    /** Acrescenta um bloco girando a um desenho já aberto (usado pelos destroços no mundo). */
    static void debris(BufferBuilder buffer, TextureAtlasSprite sprite, float r, float g, float b,
                       double x, double y, double z, double half, double angle) {
        SHARED.sprite = sprite;
        SHARED.r = r;
        SHARED.g = g;
        SHARED.b = b;
        SHARED.rx = 0.5F;
        SHARED.ry = 0.3F;
        cube(buffer, SHARED, x, y, z, half, angle);
    }

    private static final Cube SHARED = new Cube();

    private static void cube(BufferBuilder buffer, Cube c, double px, double py, double pz, double half,
                             double angle) {
        double cos = Math.cos(angle * c.rx * 2), sin = Math.sin(angle * c.rx * 2);
        double cos2 = Math.cos(angle * c.ry * 2), sin2 = Math.sin(angle * c.ry * 2);
        TextureAtlasSprite s = c.sprite;
        for (int f = 0; f < 6; f++) {
            float light = SHADE[f];
            for (int i = 0; i < 4; i++) {
                double x = FACES[f][i * 3] * half, y = FACES[f][i * 3 + 1] * half, z = FACES[f][i * 3 + 2] * half;
                double y1 = y * cos - z * sin, z1 = y * sin + z * cos;
                double x1 = x * cos2 + z1 * sin2, z2 = -x * sin2 + z1 * cos2;
                buffer.pos(px + x1, py + y1, pz + z2)
                        .tex(i == 0 || i == 1 ? s.getMinU() : s.getMaxU(), i == 0 || i == 3 ? s.getMinV() : s.getMaxV())
                        .color(c.r * light, c.g * light, c.b * light, 1F).endVertex();
            }
        }
    }

    private static BufferBuilder begin() {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1, 1, 1, 1);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        return buffer;
    }

    /** Posição {x, y, z, ângulo} de um bloco durante a explosão; usada também na reconstrução. */
    private static double[] flying(Cube c, double x, double radius, double burst, int away) {
        double unit = radius / N;
        // quem está perto do ponto de contato (x = 0) sai primeiro
        double delay = 0.3 * Math.min(1, Math.abs(x + c.x * unit) / (radius * 2));
        double t = Math.max(0, burst - delay);
        double reach = t * c.speed * radius * 2.6;
        return new double[]{x + c.x * unit + (c.x / N + away * 0.5) * reach, c.y * unit + (c.y / N + c.ry) * reach,
                c.z * unit + (c.z / N + c.rz) * reach, t * 9};
    }

    /**
     * @param burst 0 = planeta inteiro; 1 = blocos espalhados
     * @param away  -1 ou 1: lado para o qual o planeta é arremessado
     */
    static void explode(String texture, double x, double radius, double burst, int away) {
        List<Cube> cubes = cubes(texture);
        BufferBuilder buffer = begin();
        for (Cube c : cubes) {
            double[] p = flying(c, x, radius, burst, away);
            cube(buffer, c, p[0], p[1], p[2], radius / N * 0.52, p[3]);
        }
        Tessellator.getInstance().draw();
    }

    /**
     * Os mesmos blocos das duas explosões fazem a volta e formam o novo planeta.
     *
     * @param offset   distância do centro de cada planeta que explodiu
     * @param radius   raio deles
     * @param burst    continuação do movimento da explosão
     * @param progress de 0 (ainda voando) a 1 (planeta pronto)
     */
    static void assemble(String texture, double offset, double radius, double burst, double target,
                         double progress) {
        List<Cube> cubes = cubes(texture);
        BufferBuilder buffer = begin();
        double unit = target / N;
        for (int away = -1; away <= 1; away += 2) {
            for (Cube c : cubes) {
                double[] from = flying(c, away * offset, radius, burst, away);
                double p = Math.max(0, Math.min(1, progress * 1.6 - (c.speed - 0.4) * 0.4));
                double eased = p * p * (3 - 2 * p);
                double half = (radius / N + (unit - radius / N) * eased) * 0.52;
                cube(buffer, c, from[0] + (c.x * unit - from[0]) * eased, from[1] + (c.y * unit - from[1]) * eased,
                        from[2] + (c.z * unit - from[2]) * eased, half, from[3] * (1 - eased));
            }
        }
        Tessellator.getInstance().draw();
    }
}
