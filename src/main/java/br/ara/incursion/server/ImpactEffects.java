package br.ara.incursion.server;

import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketFloat;
import br.ara.incursion.network.PacketStrike;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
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

/** Raios, blocos flutuantes, cratera e rachaduras. Tudo aqui altera o mundo de verdade. */
final class ImpactEffects {
    private static final int CRACKS = 7, CRACK_LENGTH = 140;
    private static final Random RANDOM = new Random();
    private static final List<int[]> columns = new ArrayList<>();
    private static int next;
    private static int crack;
    /** meteoros a caminho: {x, y, z, tick do pouso, dimensão} */
    private static final List<int[]> meteors = new ArrayList<>();

    private ImpactEffects() {}

    static void reset() {
        columns.clear();
        next = 0;
        crack = 0;
        meteors.clear();
    }

    private static boolean natural(Material m) {
        return m == Material.GRASS || m == Material.GROUND || m == Material.ROCK || m == Material.SAND;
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
            Network.CHANNEL.sendToDimension(new PacketStrike(pos.getX(), pos.getY(), pos.getZ()), player.dimension);
            world.playSound(null, pos, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.WEATHER, 6F, 0.7F);
            if (burn) {
                // netherrack embaixo mantém o fogo aceso mesmo com chuva
                if (natural(world.getBlockState(pos.down()).getMaterial())) {
                    world.setBlockState(pos.down(), Blocks.NETHERRACK.getDefaultState(), 2);
                }
                if (world.isAirBlock(pos) && Blocks.FIRE.canPlaceBlockAt(world, pos)) {
                    world.setBlockState(pos, Blocks.FIRE.getDefaultState(), 3);
                }
            }
        }
    }

    /** @param strength 0 a 1: quantos blocos se soltam do chão. */
    static void levitate(MinecraftServer server, double strength) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            WorldServer world = player.getServerWorld();
            if (!world.provider.isSurfaceWorld()) {
                continue;
            }
            double amount = 5 * strength * strength + 0.05;
            int count = (int) amount + (RANDOM.nextDouble() < amount % 1 ? 1 : 0);
            for (int i = 0; i < count; i++) {
                BlockPos column = new BlockPos(player.posX + RANDOM.nextInt(81) - 40, 0,
                        player.posZ + RANDOM.nextInt(81) - 40);
                if (!world.isBlockLoaded(column)) {
                    continue;
                }
                BlockPos pos = world.getHeight(column).down();
                IBlockState state = world.getBlockState(pos);
                // nunca leva baús, construções de madeira ou o chão sob o jogador
                if (!natural(state.getMaterial()) || state.getBlock().hasTileEntity(state)
                        || player.getDistanceSqToCenter(pos) < 9) {
                    continue;
                }
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
                Network.CHANNEL.sendToDimension(
                        new PacketFloat(pos.getX(), pos.getY(), pos.getZ(), Block.getStateId(state)), player.dimension);
            }
        }
    }

    static final String FLOAT_TAG = "IncursionFloat";

    /** Gravidade instável: sobem 30 blocos, pairam, descem devagar e repetem. */
    static void floatMobs(MinecraftServer server, int tick) {
        java.util.Set<EntityLiving> mobs = new java.util.HashSet<>();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            mobs.addAll(player.getServerWorld().getEntitiesWithinAABB(EntityLiving.class,
                    player.getEntityBoundingBox().grow(48, 64, 48)));
        }
        for (EntityLiving mob : mobs) {
            int cycle = (tick + mob.getEntityId() % 20) % 200;
            if (cycle < 160) {
                // 60 ticks subindo a 0,5 bloco = 30 blocos
                mob.motionY = cycle < 60 ? 0.5 : cycle < 80 ? 0.04 : -0.4;
                if (tick % 4 == 0) {
                    mob.velocityChanged = true;
                }
                // protege da queda mesmo se o evento for cancelado com o mob no alto
                mob.getEntityData().setLong(FLOAT_TAG, mob.world.getTotalWorldTime() + 400);
            }
            mob.fallDistance = 0;
        }
    }

    /** Fogo caindo do céu: visual no cliente e incêndio no chão quando pousa. */
    static void fireRain(MinecraftServer server, double rate, boolean burn, int tick) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            WorldServer world = player.getServerWorld();
            if (!world.provider.isSurfaceWorld()) {
                continue;
            }
            int count = (int) rate + (RANDOM.nextDouble() < rate % 1 ? 1 : 0);
            for (int i = 0; i < count; i++) {
                double angle = RANDOM.nextDouble() * Math.PI * 2, distance = 6 + RANDOM.nextInt(55);
                BlockPos column = new BlockPos(player.posX + Math.cos(angle) * distance, 0,
                        player.posZ + Math.sin(angle) * distance);
                if (!world.isBlockLoaded(column)) {
                    continue;
                }
                BlockPos pos = world.getHeight(column);
                // block = -1 avisa o cliente de que é um meteoro
                Network.CHANNEL.sendToDimension(new PacketFloat(pos.getX(), pos.getY(), pos.getZ(), -1),
                        player.dimension);
                if (burn && RANDOM.nextBoolean()) {
                    meteors.add(new int[]{pos.getX(), pos.getY(), pos.getZ(), tick + 30, player.dimension});
                }
            }
        }
        for (java.util.Iterator<int[]> it = meteors.iterator(); it.hasNext(); ) {
            int[] m = it.next();
            if (tick < m[3]) {
                continue;
            }
            it.remove();
            WorldServer world = server.getWorld(m[4]);
            BlockPos pos = new BlockPos(m[0], m[1], m[2]);
            if (!world.isBlockLoaded(pos)) {
                continue;
            }
            if (RANDOM.nextInt(4) == 0 && natural(world.getBlockState(pos.down()).getMaterial())) {
                world.setBlockState(pos.down(), Blocks.NETHERRACK.getDefaultState(), 2);
            }
            if (world.isAirBlock(pos) && Blocks.FIRE.canPlaceBlockAt(world, pos)) {
                world.setBlockState(pos, Blocks.FIRE.getDefaultState(), 3);
            }
        }
    }

    static void destroy(WorldServer world, IncursionState state) {
        VisualSettings v = state.visual;
        int max = Math.max(16, Math.min(96, v.craterRadius));
        double damage = PlanetPath.damage(state.remainingTicks);
        double current = PlanetPath.craterRadius(damage, max);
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
        int budget = 350;
        while (budget > 0 && next < columns.size()) {
            int[] c = columns.get(next);
            double d2 = c[0] * c[0] + c[1] * c[1];
            if (d2 > current * current) {
                break;
            }
            next++;
            int depth = (int) (30 * (1 - d2 / (max * max))) + 2 + RANDOM.nextInt(3);
            budget -= trench(world, state.impactX + c[0], state.impactZ + c[1],
                    Math.max(8, state.impactY - depth), state.impactY + 48, RANDOM.nextInt(4) == 0);
        }
        // rachaduras gigantes: atravessam a pedra, com obsidiana e lava no fundo
        int goal = (int) (CRACK_LENGTH * Math.min(1, damage * 1.3));
        // uma fileira a cada 2 ticks: mudar muitos blocos de uma vez trava o jogo
        for (int step = 0; step < 1 && crack < goal && state.remainingTicks % 2 == 0; step++) {
            crack++;
            int width = 2 + (int) (3 * (1 - crack / (double) CRACK_LENGTH));
            for (int i = 0; i < CRACKS; i++) {
                // a primeira rachadura vai na direção do jogador (sul)
                double angle = Math.PI * 3 / 4 + i * Math.PI * 2 / CRACKS + Math.sin(crack * 0.09 + i * 2) * 0.12;
                double cx = state.impactX + Math.cos(angle) * crack + Math.sin(crack * 0.45 + i) * 2;
                double cz = state.impactZ + Math.sin(angle) * crack;
                for (int w = -width / 2; w <= width / 2; w++) {
                    int x = (int) Math.floor(cx - Math.sin(angle) * w);
                    int z = (int) Math.floor(cz + Math.cos(angle) * w);
                    trench(world, x, z, Math.max(9, state.impactY - 40), state.impactY + 48, true);
                }
            }
        }
    }

    /** Abre uma coluna até o fundo e devolve quantos blocos mudaram. */
    private static int trench(WorldServer world, int x, int z, int bottom, int limit, boolean lava) {
        BlockPos column = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(column)) {
            return 1;
        }
        int top = Math.min(world.getHeight(column).getY(), limit);
        if (top <= bottom) {
            return 1;
        }
        int changed = 1;
        for (int y = top; y >= bottom; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (!world.isAirBlock(p) && world.getBlockState(p).getBlock() != Blocks.BEDROCK) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                changed++;
            }
        }
        world.setBlockState(new BlockPos(x, bottom - 1, z), Blocks.OBSIDIAN.getDefaultState(), 2);
        if (lava) {
            world.setBlockState(new BlockPos(x, bottom, z), Blocks.LAVA.getDefaultState(), 2);
        }
        return changed;
    }
}
