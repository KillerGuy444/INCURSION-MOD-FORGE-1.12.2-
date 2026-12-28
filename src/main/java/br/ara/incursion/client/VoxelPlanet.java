package br.ara.incursion.client;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.BiomeColorHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Planeta redondo feito de blocos, copiando o terreno em volta do jogador. */
final class VoxelPlanet {
    private static final int N = 22, MAX = N + 6, SIZE = MAX * 2, CLUSTER = 7;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static List<Cluster> clusters;

    private static final class Skin {
        TextureAtlasSprite sprite;
        float r = 1, g = 1, b = 1;
    }

    private static final class Face {
        final float[] xyz = new float[12];
        Skin skin;
        float light;
    }

    private static final class Cluster {
        final List<Face> faces = new ArrayList<>();
        float x, y, z;
        float spread;
    }

    private VoxelPlanet() {}

    static void clear() {
        clusters = null;
    }

    private static Skin skin(String sprite, int color) {
        Skin s = new Skin();
        s.sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(sprite);
        s.r = (color >> 16 & 255) / 255F;
        s.g = (color >> 8 & 255) / 255F;
        s.b = (color & 255) / 255F;
        return s;
    }

    private static Skin surface(WorldClient world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == Blocks.GRASS) {
            return skin("minecraft:blocks/grass_top", BiomeColorHelper.getGrassColorAtPos(world, pos));
        }
        if (state.getMaterial() == Material.LEAVES) {
            return skin("minecraft:blocks/leaves_oak", BiomeColorHelper.getFoliageColorAtPos(world, pos));
        }
        if (state.getMaterial() == Material.WATER) {
            return skin("minecraft:blocks/water_still", BiomeColorHelper.getWaterColorAtPos(world, pos));
        }
        if (state.getMaterial() == Material.LAVA) {
            return skin("minecraft:blocks/lava_still", 0xFFFFFF);
        }
        if (state.getMaterial() == Material.AIR) {
            return skin("minecraft:blocks/stone", 0xFFFFFF);
        }
        Skin s = new Skin();
        s.sprite = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getTexture(state);
        return s;
    }

    private static void build() {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.world;
        int range = Math.max(48, Math.min(128, (mc.gameSettings.renderDistanceChunks - 1) * 16));
        BlockPos center = new BlockPos(mc.player);
        Skin dirt = skin("minecraft:blocks/dirt", 0xFFFFFF);
        Skin stone = skin("minecraft:blocks/stone", 0xFFFFFF);
        Skin magma = skin("minecraft:blocks/magma", 0xFFFFFF);
        Skin[][][] voxels = new Skin[SIZE][SIZE][SIZE];
        Map<Long, Object[]> columns = new HashMap<>();
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    double dx = x - MAX + 0.5, dy = y - MAX + 0.5, dz = z - MAX + 0.5;
                    double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (r > MAX) {
                        continue;
                    }
                    // longitude espelhada (sem emenda) e latitude viram coordenadas do seu mundo
                    double u = Math.abs(Math.atan2(dz, dx)) / Math.PI * 2 - 1;
                    double v = Math.asin(dy / Math.max(r, 0.001)) / Math.PI * 2;
                    BlockPos column = center.add((int) (u * range), 0, (int) (v * range));
                    Object[] data = columns.get(column.toLong());
                    if (data == null) {
                        BlockPos top = world.isBlockLoaded(column) ? world.getHeight(column).down() : center.down();
                        data = new Object[]{top.getY(), surface(world, top)};
                        columns.put(column.toLong(), data);
                    }
                    int relief = Math.max(-2, Math.min(5, ((Integer) data[0] - world.getSeaLevel()) / 4));
                    double depth = N + relief - r;
                    if (depth >= 0) {
                        voxels[x][y][z] = depth < 1.2 ? (Skin) data[1] : depth < 4 ? dirt : depth < N - 7 ? stone : magma;
                    }
                }
            }
        }
        Map<Integer, Cluster> map = new HashMap<>();
        Random random = new Random(7);
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    if (voxels[x][y][z] == null) {
                        continue;
                    }
                    int key = x / CLUSTER * 10000 + y / CLUSTER * 100 + z / CLUSTER;
                    for (int[] side : SIDES) {
                        int ax = x + side[0], ay = y + side[1], az = z + side[2];
                        boolean inside = ax >= 0 && ay >= 0 && az >= 0 && ax < SIZE && ay < SIZE && az < SIZE;
                        // faces entre pedaços diferentes também são criadas: aparecem quando ele se parte
                        if (inside && voxels[ax][ay][az] != null
                                && ax / CLUSTER * 10000 + ay / CLUSTER * 100 + az / CLUSTER == key) {
                            continue;
                        }
                        Cluster cluster = map.get(key);
                        if (cluster == null) {
                            cluster = new Cluster();
                            cluster.x = (x / CLUSTER + 0.5F) * CLUSTER - MAX;
                            cluster.y = (y / CLUSTER + 0.5F) * CLUSTER - MAX;
                            cluster.z = (z / CLUSTER + 0.5F) * CLUSTER - MAX;
                            cluster.spread = 0.5F + random.nextFloat();
                            map.put(key, cluster);
                        }
                        cluster.faces.add(face(x - MAX, y - MAX, z - MAX, side, voxels[x][y][z]));
                    }
                }
            }
        }
        clusters = new ArrayList<>(map.values());
    }

    private static Face face(int x, int y, int z, int[] side, Skin skin) {
        Face f = new Face();
        f.skin = skin;
        int axis = side[0] != 0 ? 0 : side[1] != 0 ? 1 : 2;
        int[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            float[] p = {x, y, z};
            p[axis] += side[axis] > 0 ? 1 : 0;
            p[(axis + 1) % 3] += corners[i][0];
            p[(axis + 2) % 3] += corners[i][1];
            System.arraycopy(p, 0, f.xyz, i * 3, 3);
        }
        double len = Math.sqrt((x + 0.5) * (x + 0.5) + (y + 0.5) * (y + 0.5) + (z + 0.5) * (z + 0.5)) + 0.001;
        double nx = (x + 0.5) / len * 0.6 + side[0] * 0.4;
        double ny = (y + 0.5) / len * 0.6 + side[1] * 0.4;
        double nz = (z + 0.5) / len * 0.6 + side[2] * 0.4;
        f.light = (float) Math.min(1, 0.4 + 0.7 * Math.max(0, nx * -0.45 + ny * 0.5 + nz * 0.74));
        return f;
    }

    /** Planeta no céu do mundo; a base se despedaça conforme damage vai de 0 a 1. */
    static void renderSky(float[] tint, float alpha, Vec3d center, double radius, float spin,
                          double damage, double limit) {
        if (clusters == null) {
            build();
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1, 1, 1, 1);
        double scale = radius / N;
        double angle = Math.toRadians(spin), cos = Math.cos(angle), sin = Math.sin(angle);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        // 1ª passada grava só a profundidade, para a transparência não mostrar o lado de trás
        for (int pass = 0; pass < 2; pass++) {
            GlStateManager.colorMask(pass == 1, pass == 1, pass == 1, pass == 1);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (Cluster c : clusters) {
                double breaksAt = (c.y / N + 1) * 2.2 + (c.spread - 0.5) * 0.15;
                double t = Math.max(0, damage - breaksAt) * 60;
                double length = Math.sqrt(c.x * c.x + c.z * c.z) + 1;
                double ox = c.x / length * t * 0.25 * c.spread;
                double oy = t * 0.2 * c.spread - t * t * 0.006;
                double oz = c.z / length * t * 0.25 * c.spread;
                for (Face f : c.faces) {
                    TextureAtlasSprite s = f.skin.sprite;
                    for (int i = 0; i < 4; i++) {
                        double lx = f.xyz[i * 3] + ox, ly = f.xyz[i * 3 + 1] + oy, lz = f.xyz[i * 3 + 2] + oz;
                        double x = center.x + (lx * cos + lz * sin) * scale;
                        double y = center.y + ly * scale;
                        double z = center.z + (-lx * sin + lz * cos) * scale;
                        double k = PlanetMesh.compress(x, y, z, limit);
                        buffer.pos(x * k, y * k, z * k)
                                .tex(i == 0 || i == 3 ? s.getMinU() : s.getMaxU(), i < 2 ? s.getMinV() : s.getMaxV())
                                .color(f.skin.r * f.light * tint[0], f.skin.g * f.light * tint[1],
                                        f.skin.b * f.light * tint[2], alpha)
                                .endVertex();
                    }
                }
            }
            tess.draw();
        }
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.disableBlend();
    }

    /**
     * @param tint2 cor de metade dos pedaços (null = tudo com tint)
     * @param burst 0 = inteiro; até 1 os pedaços se soltam, começando pelo lado +x
     * @param gather de 0 a 1 os pedaços espalhados se juntam (1 = inteiro)
     */
    static void render(float[] tint, float[] tint2, double cx, double cy, double cz, double radius, float spin,
                       double burst, double gather) {
        if (clusters == null) {
            build();
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, cz);
        double scale = radius / N;
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.rotate(spin, 0, 1, 0);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        int index = 0;
        for (Cluster c : clusters) {
            float[] color = tint2 != null && (index++ & 1) == 0 ? tint2 : tint;
            double length = Math.sqrt(c.x * c.x + c.y * c.y + c.z * c.z) + 1;
            double breaksAt = 0.45 * (1 - c.x / length) / 2;
            double t = Math.max(0, burst - breaksAt) * 100;
            GlStateManager.pushMatrix();
            if (t > 0) {
                GlStateManager.translate(c.x + c.x / length * t * 0.5 * c.spread,
                        c.y + c.y / length * t * 0.5 * c.spread, c.z + c.z / length * t * 0.5 * c.spread);
                GlStateManager.rotate((float) (t * 4 * c.spread), c.z, 0.3F, -c.x);
                GlStateManager.translate(-c.x, -c.y, -c.z);
            } else if (gather < 1) {
                double away = Math.pow(1 - Math.min(1, gather * (0.7 + c.spread * 0.6)), 2);
                GlStateManager.translate(c.x + c.x * away * 5 * c.spread, c.y + c.y * away * 5 * c.spread,
                        c.z + c.z * away * 5 * c.spread);
                GlStateManager.rotate((float) (away * 360 * c.spread), c.z, 0.3F, -c.x);
                GlStateManager.translate(-c.x, -c.y, -c.z);
            }
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (Face f : c.faces) {
                TextureAtlasSprite s = f.skin.sprite;
                for (int i = 0; i < 4; i++) {
                    buffer.pos(f.xyz[i * 3], f.xyz[i * 3 + 1], f.xyz[i * 3 + 2])
                            .tex(i == 0 || i == 3 ? s.getMinU() : s.getMaxU(), i < 2 ? s.getMinV() : s.getMaxV())
                            .color(f.skin.r * f.light * color[0], f.skin.g * f.light * color[1],
                                    f.skin.b * f.light * color[2], 1F)
                            .endVertex();
                }
            }
            tess.draw();
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
    }
}
