package br.ara.incursion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/** Ventania: som contínuo, riscos de vento, folhas e poeira. */
final class StormWind {
    private static final Random RANDOM = new Random();
    private static Howl howl;

    private static final class Howl extends MovingSound {
        Howl() {
            super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.WEATHER);
            this.repeat = true;
            this.repeatDelay = 0;
            this.volume = 0.05F;
            this.attenuationType = AttenuationType.NONE;
        }

        @Override
        public void update() {
            float k = ClientIncursion.storm();
            if (k <= 0) {
                this.donePlaying = true;
                return;
            }
            this.volume = 0.05F + 0.55F * k;
            this.pitch = 0.8F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 700.0);
        }
    }

    private StormWind() {}

    /** @param azimuth direção para onde o vento sopra */
    static void tick(float strength, float azimuth) {
        Minecraft mc = Minecraft.getMinecraft();
        if (strength <= 0 || mc.player == null) {
            howl = null;
            return;
        }
        if (howl == null || !mc.getSoundHandler().isSoundPlaying(howl)) {
            howl = new Howl();
            mc.getSoundHandler().playSound(howl);
        }
        double az = Math.toRadians(azimuth), vx = -Math.sin(az), vz = Math.cos(az);
        for (int i = 0; i < 14 * strength; i++) {
            double x = mc.player.posX + RANDOM.nextInt(33) - 16 - vx * 8;
            double y = mc.player.posY + RANDOM.nextDouble() * 9;
            double z = mc.player.posZ + RANDOM.nextInt(33) - 16 - vz * 8;
            if (i % 3 == 0) {
                mc.world.spawnParticle(EnumParticleTypes.CLOUD, x, y, z, vx * 0.6, 0.02, vz * 0.6);
            } else {
                mc.world.spawnParticle(EnumParticleTypes.BLOCK_DUST, x, y, z, vx * 1.2, 0.1, vz * 1.2,
                        net.minecraft.block.Block.getStateId(
                                (i % 3 == 1 ? Blocks.LEAVES : Blocks.DIRT).getDefaultState()));
            }
        }
    }

    /** Riscos claros atravessando o ar; (0,0,0) é o jogador. */
    static void render(double time, float strength, float azimuth) {
        if (strength <= 0) {
            return;
        }
        double az = Math.toRadians(azimuth), vx = -Math.sin(az), vz = Math.cos(az);
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        Random random = new Random(12);
        for (int i = 0; i < 220; i++) {
            double side = random.nextDouble() * 40 - 20, height = random.nextDouble() * 14 - 2;
            double travel = (random.nextDouble() * 40 + time * (0.9 + random.nextDouble())) % 40 - 20;
            double x = vx * travel - vz * side, z = vz * travel + vx * side;
            double y = height + Math.sin(time * 0.2 + i) * 0.3;
            double length = 1.5 + random.nextDouble() * 2.5;
            float alpha = (float) (0.28 * strength * (1 - Math.abs(travel) / 20));
            buffer.pos(x, y, z).color(1F, 1F, 1F, 0F).endVertex();
            buffer.pos(x + vx * length, y + 0.03, z + vz * length).color(1F, 1F, 1F, alpha).endVertex();
            buffer.pos(x + vx * length, y - 0.03, z + vz * length).color(1F, 1F, 1F, alpha).endVertex();
            buffer.pos(x, y - 0.01, z).color(1F, 1F, 1F, 0F).endVertex();
        }
        tess.draw();
        PlanetMesh.restore();
    }
}
