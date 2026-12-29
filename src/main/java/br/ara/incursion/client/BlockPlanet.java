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
                    if (r > N || r < N - 2.2) {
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
                    paint(c, color, r < N - 1.1, random);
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

    /**
     * @param burst 0 = planeta inteiro; 1 = blocos espalhados
     * @param away  -1 ou 1: lado para o qual o planeta é arremessado
     */
    static void explode(String texture, double x, double radius, double burst, int away) {
        List<Cube> cubes = cubes(texture);
        BufferBuilder buffer = begin();
        double unit = radius / N;
        for (Cube c : cubes) {
            // quem está perto do ponto de contato (x = 0) sai primeiro
            double delay = 0.3 * Math.min(1, Math.abs(x + c.x * unit) / (radius * 2));
            double t = Math.max(0, burst - delay);
            double reach = t * c.speed * radius * 2.6;
            cube(buffer, c, x + c.x * unit + (c.x / N + away * 0.5) * reach, c.y * unit + (c.y / N + c.ry) * reach,
                    c.z * unit + (c.z / N + c.rz) * reach, unit * 0.52, t * 9);
        }
        Tessellator.getInstance().draw();
    }

    /** Blocos dos dois mundos voam até formar o novo planeta (progress de 0 a 1). */
    static void assemble(String target, String first, String second, double radius, double progress) {
        List<Cube> to = cubes(target), a = cubes(first), b = cubes(second);
        BufferBuilder buffer = begin();
        double unit = radius / N;
        for (int i = 0; i < to.size(); i++) {
            Cube c = to.get(i);
            List<Cube> source = (i & 1) == 0 ? a : b;
            Cube from = source.get(i % source.size());
            double p = Math.max(0, Math.min(1, progress * 1.6 - (c.speed - 0.4) * 0.4));
            double eased = p * p * (3 - 2 * p);
            double far = radius * (1.6 + from.speed * 1.8);
            double x = from.x / N * far + from.rx * radius, y = from.y / N * far + from.ry * radius;
            double z = from.z / N * far + from.rz * radius;
            // o bloco mantém a aparência do mundo de origem até quase encaixar
            Cube look = eased < 0.7 ? from : c;
            double swirl = (1 - eased) * 2.5;
            double sx = x * Math.cos(swirl) - z * Math.sin(swirl), sz = x * Math.sin(swirl) + z * Math.cos(swirl);
            cube(buffer, look, sx + (c.x * unit - sx) * eased, y + (c.y * unit - y) * eased,
                    sz + (c.z * unit - sz) * eased, unit * 0.52, (1 - eased) * 8);
        }
        Tessellator.getInstance().draw();
    }
}
