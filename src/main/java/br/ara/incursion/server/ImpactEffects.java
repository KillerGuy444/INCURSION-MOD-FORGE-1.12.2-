package br.ara.incursion.server;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketStrike;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Raios, fogo, cratera e lava. Tudo aqui altera o mundo de verdade. */
final class ImpactEffects {
    private static final Random RANDOM = new Random();
    private static final List<int[]> columns = new ArrayList<>();
    private static int next;
    private static int fissure;

    private ImpactEffects() {}

    static void reset() {
        columns.clear();
        next = 0;
        fissure = 0;
    }

    static void lightning(MinecraftServer server, boolean burn) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            WorldServer world = player.getServerWorld();
            if (!world.provider.isSurfaceWorld() || RANDOM.nextInt(30) != 0) {
                continue;
            }
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double distance = 15 + RANDOM.nextInt(45);
            BlockPos column = new BlockPos(player.posX + Math.cos(angle) * distance, 0,
                    player.posZ + Math.sin(angle) * distance);
            if (!world.isBlockLoaded(column)) {
                continue;
            }
            BlockPos pos = world.getHeight(column);
            Network.CHANNEL.sendToDimension(new PacketStrike(pos.getX(), pos.getY(), pos.getZ()),
                    player.dimension);
            world.playSound(null, pos, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.WEATHER, 6F, 0.7F);
            if (burn) {
                ignite(world, pos);
            }
        }
    }

    private static void ignite(WorldServer world, BlockPos pos) {
        BlockPos ground = pos.down();
        Material material = world.getBlockState(ground).getMaterial();
        // netherrack embaixo mantém o fogo aceso mesmo com chuva
        if (material == Material.GRASS || material == Material.GROUND || material == Material.ROCK
                || material == Material.SAND) {
            world.setBlockState(ground, Blocks.NETHERRACK.getDefaultState(), 2);
        }
        if (world.isAirBlock(pos) && Blocks.FIRE.canPlaceBlockAt(world, pos)) {
            world.setBlockState(pos, Blocks.FIRE.getDefaultState(), 3);
        }
    }

    /** Cratera que cresce do centro para fora, com rachaduras de lava na frente dela. */
    static void crater(WorldServer world, IncursionState state, int tick) {
        VisualSettings v = state.visual;
        int max = Math.max(16, Math.min(96, v.craterRadius));
        double impact = PlanetPath.impact(state.remainingTicks, v.collisionSeconds * 20, v.aftermathSeconds * 20);
        double current = PlanetPath.craterRadius(impact, max);
        if (columns.isEmpty()) {
            for (int x = -max; x <= max; x++) {
                for (int z = -max; z <= max; z++) {
                    if (x * x + z * z <= max * max) {
                        columns.add(new int[]{x, z});
                    }
                }
            }
            columns.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        }
        int budget = 1500;
        while (budget > 0 && next < columns.size()) {
            int[] c = columns.get(next);
            double d2 = c[0] * c[0] + c[1] * c[1];
            if (d2 > current * current) {
                break;
            }
            next++;
            int depth = (int) (30 * (1 - d2 / (max * max))) + 2 + RANDOM.nextInt(3);
            budget -= carve(world, state, state.impactX + c[0], state.impactZ + c[1], depth, 4);
        }
        while (fissure < current * 1.45) {
            fissure++;
            for (int ray = 0; ray < 9; ray++) {
                double angle = ray * Math.PI * 2 / 9 + Math.sin(fissure * 0.17 + ray) * 0.18;
                int x = state.impactX + (int) (Math.cos(angle) * fissure);
                int z = state.impactZ + (int) (Math.sin(angle) * fissure);
                carve(world, state, x, z, 9, 1);
                carve(world, state, x + 1, z, 7, 1);
            }
        }
        if (tick % 2 == 0) {
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double distance = current + 1 + RANDOM.nextInt(6);
            BlockPos column = new BlockPos(state.impactX + Math.cos(angle) * distance, 0,
                    state.impactZ + Math.sin(angle) * distance);
            if (world.isBlockLoaded(column)) {
                BlockPos pos = world.getHeight(column);
                if (world.isAirBlock(pos)) {
                    world.setBlockState(pos, Blocks.FLOWING_LAVA.getDefaultState(), 3);
                }
            }
        }
    }

    /** Remove uma coluna até a profundidade pedida e devolve quantos blocos mudaram. */
    private static int carve(WorldServer world, IncursionState state, int x, int z, int depth, int lavaChance) {
        BlockPos column = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(column)) {
            return 1;
        }
        int bottom = Math.max(5, state.impactY - depth);
        int top = Math.min(world.getHeight(column).getY(), state.impactY + 48);
        int changed = 1;
        for (int y = top; y >= bottom; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (!world.isAirBlock(p) && world.getBlockState(p).getBlock() != Blocks.BEDROCK) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                changed++;
            }
        }
        if (top >= bottom && (lavaChance == 1 || RANDOM.nextInt(lavaChance) == 0)) {
            world.setBlockState(new BlockPos(x, bottom - 1, z),
                    (RANDOM.nextBoolean() ? Blocks.LAVA : Blocks.MAGMA).getDefaultState(), 2);
        }
        return changed;
    }
}
