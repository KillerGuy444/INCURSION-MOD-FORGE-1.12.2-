package br.ara.incursion.client;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Blocos arremessados e raios vermelhos (apenas visuais). */
final class ClientEffects {
    private static final Random RANDOM = new Random();
    private static final List<Debris> DEBRIS = new ArrayList<>();
    private static final List<Bolt> BOLTS = new ArrayList<>();
    /** {x, y, z, dano} enquanto os planetas estão se destruindo. */
    private static double[] impact;

    private static final class Debris {
        double x, y, z, px, py, pz, mx, my, mz;
        float size;
        int age;
        IBlockState block;
        /** flutua para o céu em vez de cair */
        boolean rising;
    }

    private static final class Bolt {
        double x, y, z;
        long seed;
        int age;
    }

    private ClientEffects() {}

    static void clear() {
        DEBRIS.clear();
        BOLTS.clear();
        BlockPlanet.clear();
        impact = null;
    }

    static void strike(int x, int y, int z) {
        Bolt bolt = new Bolt();
        bolt.x = x + 0.5;
        bolt.y = y;
        bolt.z = z + 0.5;
        bolt.seed = RANDOM.nextLong();
        BOLTS.add(bolt);
    }

    static void floating(int x, int y, int z, int block) {
        if (DEBRIS.size() >= 900) {
            return;
        }
        Debris d = new Debris();
        d.x = d.px = x + 0.5;
        d.y = d.py = y + 0.5;
        d.z = d.pz = z + 0.5;
        d.my = 0.02 + RANDOM.nextDouble() * 0.05;
        d.size = 1F;
        d.rising = true;
        d.block = net.minecraft.block.Block.getStateById(block);
        DEBRIS.add(d);
    }

    private static IBlockState randomBlock() {
        IBlockState stone = Blocks.STONE.getDefaultState();
        IBlockState[] blocks = {Blocks.GRASS.getDefaultState(), Blocks.DIRT.getDefaultState(), stone,
                stone.withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE),
                stone.withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE),
                Blocks.MAGMA.getDefaultState()};
        return blocks[RANDOM.nextInt(blocks.length)];
    }

    static void tick(IncursionState s) {
        for (Iterator<Bolt> it = BOLTS.iterator(); it.hasNext(); ) {
            if (++it.next().age > 8) {
                it.remove();
            }
        }
        for (Iterator<Debris> it = DEBRIS.iterator(); it.hasNext(); ) {
            Debris d = it.next();
            d.px = d.x;
            d.py = d.y;
            d.pz = d.z;
            d.x += d.mx;
            d.y += d.my;
            d.z += d.mz;
            d.my += d.rising ? 0.002 : -0.035;
            if (++d.age > (d.rising ? 320 : 110)) {
                it.remove();
            }
        }
        VisualSettings v = s.visual;
        Minecraft mc = Minecraft.getMinecraft();
        if (v == null || !s.collided || mc.player == null || mc.player.dimension != s.impactDim) {
            return;
        }
        double damage = PlanetPath.damage(s.remainingTicks);
        impact = new double[]{s.impactX, s.impactY, s.impactZ, damage};
        // pedaços do planeta invasor caindo como blocos e explosões no ponto de contato
        for (int i = 0; i < 10 && DEBRIS.size() < 900; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2, spread = RANDOM.nextDouble() * (15 + 50 * damage);
            Debris d = new Debris();
            d.x = d.px = s.impactX + Math.cos(angle) * spread;
            d.y = d.py = s.impactY + 4 + RANDOM.nextDouble() * 35 * damage;
            d.z = d.pz = s.impactZ + Math.sin(angle) * spread;
            d.mx = Math.cos(angle) * (0.3 + RANDOM.nextDouble() * 1.3);
            d.my = RANDOM.nextDouble() * 1.6 - 0.2;
            d.mz = Math.sin(angle) * (0.3 + RANDOM.nextDouble() * 1.3);
            d.size = 1.5F + RANDOM.nextFloat() * 3.5F;
            d.block = randomBlock();
            DEBRIS.add(d);
        }
        for (int i = 0; i < 5; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2, ring = 6 + 110 * damage;
            mc.world.spawnParticle(net.minecraft.util.EnumParticleTypes.EXPLOSION_HUGE, true,
                    s.impactX + Math.cos(angle) * ring * (i < 3 ? 1 : RANDOM.nextDouble()),
                    s.impactY + 2 + RANDOM.nextInt(8), s.impactZ + Math.sin(angle) * ring, 0, 0, 0);
        }
        if (s.remainingTicks % 12 == 0) {
            mc.world.playSound(mc.player.posX, mc.player.posY, mc.player.posZ,
                    net.minecraft.init.SoundEvents.ENTITY_GENERIC_EXPLODE, net.minecraft.util.SoundCategory.WEATHER,
                    1.5F, 0.5F + RANDOM.nextFloat() * 0.4F, false);
        }
        double crater = PlanetPath.craterRadius(damage, v.craterRadius);
        for (int i = 0; i < 12 && DEBRIS.size() < 900; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double speed = 0.2 + RANDOM.nextDouble() * 0.9;
            Debris d = new Debris();
            d.x = d.px = s.impactX + Math.cos(angle) * crater;
            d.y = d.py = s.impactY + 1;
            d.z = d.pz = s.impactZ + Math.sin(angle) * crater;
            d.mx = Math.cos(angle) * speed;
            d.my = 0.5 + RANDOM.nextDouble() * 1.4;
            d.mz = Math.sin(angle) * speed;
            d.size = 0.8F + RANDOM.nextFloat() * 2.4F;
            d.block = randomBlock();
            DEBRIS.add(d);
        }
    }

    /** Bola de fogo no contato e muralha de poeira que se espalha pelo chão. */
    private static void blast(double x, double y, double z, double damage) {
        float fade = (float) Math.max(0.15, 1 - damage);
        PlanetMesh.glow(x, y, z, 10 + 30 * damage, new float[]{1F, 0.6F, 0.15F}, 0.35F * fade + 0.1F);
        PlanetMesh.glow(x, y, z, 5 + 14 * damage, new float[]{1F, 0.95F, 0.7F}, 0.5F * fade);
        PlanetMesh.additive();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        double radius = 8 + 160 * damage, height = 10 + 22 * damage;
        buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 72; i++) {
            double a = Math.PI * 2 * i / 72, wave = 1 + 0.35 * Math.sin(i * 2.7) * Math.sin(i * 0.9);
            double px = x + Math.cos(a) * radius, pz = z + Math.sin(a) * radius;
            buffer.pos(px, y - 3, pz).color(0.45F, 0.32F, 0.22F, 0.75F * fade).endVertex();
            buffer.pos(px, y + height * wave, pz).color(0.55F, 0.45F, 0.38F, 0F).endVertex();
        }
        tess.draw();
        PlanetMesh.restore();
    }

    static void render(double camX, double camY, double camZ, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        BlockRendererDispatcher renderer = mc.getBlockRendererDispatcher();
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        for (Debris d : DEBRIS) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(d.px + (d.x - d.px) * partialTicks - camX,
                    d.py + (d.y - d.py) * partialTicks - camY, d.pz + (d.z - d.pz) * partialTicks - camZ);
            GlStateManager.rotate((d.age + partialTicks) * (d.rising ? 1 : 9), 1, 0.6F, 0.3F);
            GlStateManager.scale(d.size, d.size, d.size);
            renderer.renderBlockBrightness(d.block, 1F);
            GlStateManager.popMatrix();
        }
        if (impact != null) {
            blast(impact[0] - camX, impact[1] - camY, impact[2] - camZ, impact[3]);
        }
        if (BOLTS.isEmpty()) {
            return;
        }
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Bolt bolt : BOLTS) {
            Random random = new Random(bolt.seed);
            double x = bolt.x - camX, y = bolt.y - camY, z = bolt.z - camZ;
            for (int segment = 0; segment < 12; segment++) {
                double nx = x + random.nextGaussian() * 1.6, ny = y + 7, nz = z + random.nextGaussian() * 1.6;
                // duas faixas cruzadas: um halo vermelho e um miolo mais claro
                for (double width : new double[]{0.6, 0.15}) {
                    float green = width < 0.3 ? 0.45F : 0F;
                    buffer.pos(x - width, y, z).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(x + width, y, z).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(nx + width, ny, nz).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(nx - width, ny, nz).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(x, y, z - width).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(x, y, z + width).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(nx, ny, nz + width).color(1F, green, green, 0.8F).endVertex();
                    buffer.pos(nx, ny, nz - width).color(1F, green, green, 0.8F).endVertex();
                }
                x = nx;
                y = ny;
                z = nz;
            }
        }
        tess.draw();
        PlanetMesh.restore();
    }
}
