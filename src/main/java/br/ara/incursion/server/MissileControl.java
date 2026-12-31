package br.ara.incursion.server;

import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.content.ModContent;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketFloat;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Mísseis em voo. Tipos no pacote: -2 nosso, -3 ARGOS, -4 inimigo. */
public final class MissileControl {
    private static final Random RANDOM = new Random();
    private static final int FLIGHT = 100;

    private static final class Flight {
        int ticks;
        int dimension;
        BlockPos pos;
        boolean incoming;
        boolean argos;
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();

    private MissileControl() {}

    static void reset() {
        FLIGHTS.clear();
    }

    private static Flight add(BlockPos pos, int dimension, int ticks, boolean incoming, boolean argos) {
        Flight f = new Flight();
        f.pos = pos;
        f.dimension = dimension;
        f.ticks = ticks;
        f.incoming = incoming;
        f.argos = argos;
        FLIGHTS.add(f);
        return f;
    }

    private static void message(World world, String text) {
        world.getMinecraftServer().getPlayerList().sendMessage(new TextComponentString(text));
    }

    /** @return false se não houve lançamento (o míssil continua na plataforma). */
    public static boolean launch(World world, BlockPos origin, boolean argos) {
        if (!world.provider.isSurfaceWorld() || !IncursionManager.planetPresent()) {
            message(world, "Lançamento cancelado: nenhum planeta no céu.");
            return false;
        }
        if (!world.canSeeSky(origin.up())) {
            message(world, "Lançamento cancelado: a plataforma precisa ver o céu.");
            return false;
        }
        int dimension = world.provider.getDimension();
        add(origin, dimension, FLIGHT, false, argos);
        Network.CHANNEL.sendToDimension(new PacketFloat(origin.getX() + 1, origin.getY() + 1, origin.getZ() + 1,
                argos ? -3 : -2), dimension);
        world.playSound(null, origin, SoundEvents.ENTITY_FIREWORK_LAUNCH, SoundCategory.BLOCKS, 6F, 0.5F);
        // o outro mundo revida
        double angle = RANDOM.nextDouble() * Math.PI * 2;
        double distance = 14 + RANDOM.nextInt(22);
        BlockPos target = new BlockPos(origin.getX() + Math.cos(angle) * distance, 0,
                origin.getZ() + Math.sin(angle) * distance);
        add(target, dimension, FLIGHT + 40, true, false);
        return true;
    }

    static void tick(MinecraftServer server) {
        List<Flight> arrived = new ArrayList<>();
        for (Flight f : new ArrayList<>(FLIGHTS)) {
            f.ticks--;
            if (f.incoming && f.ticks == FLIGHT) {
                WorldServer world = server.getWorld(f.dimension);
                f.pos = world.getHeight(f.pos);
                Network.CHANNEL.sendToDimension(new PacketFloat(f.pos.getX(), f.pos.getY(), f.pos.getZ(), -4),
                        f.dimension);
            }
            if (f.ticks <= 0) {
                arrived.add(f);
            }
        }
        FLIGHTS.removeAll(arrived);
        for (Flight f : arrived) {
            if (f.incoming) {
                land(server.getWorld(f.dimension), f.pos);
            } else {
                IncursionManager.missileHit(f.argos);
            }
        }
    }

    /** 1 em cada 10 mísseis inimigos falha e pode ser recolhido; os outros explodem. */
    private static void land(WorldServer world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        if (RANDOM.nextInt(10) == 0) {
            EntityItem item = new EntityItem(world, x, y, z, new ItemStack(ModContent.ARGOS));
            item.setNoDespawn();
            world.spawnEntity(item);
            message(world, "Um míssil ARGOS caiu sem explodir!");
        } else {
            world.createExplosion(null, x, y, z, 3F, IncursionConfig.get().visual.destroyTerrain);
        }
    }
}
