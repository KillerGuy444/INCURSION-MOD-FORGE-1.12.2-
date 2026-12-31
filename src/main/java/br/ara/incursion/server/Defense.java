package br.ara.incursion.server;

import br.ara.incursion.content.ModContent;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketMissile;
import br.ara.incursion.network.PacketState;
import net.minecraft.advancements.Advancement;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Mísseis, contra-ataque e a retirada do planeta quando o mundo é salvo. */
public final class Defense {
    public static final int HITS_TO_WIN = 100;
    /** Ticks do planeta se afastando e, depois, atravessando o céu quebrado. */
    public static final int RETREAT = 400;
    private static final Random RANDOM = new Random();
    /** {tick de chegada, tipo, x, y, z, dimensão} */
    private static final List<int[]> flights = new ArrayList<>();
    private static int now;
    private static int leaving = -1;
    private static IncursionState farewell;

    private Defense() {}

    static void reset() {
        flights.clear();
        leaving = -1;
        farewell = null;
    }

    private static void say(String text) {
        for (EntityPlayerMP player : IncursionManager.server().getPlayerList().getPlayers()) {
            player.sendStatusMessage(new TextComponentString(text), true);
        }
    }

    /** @return false se não há planeta para atingir (o míssil continua na plataforma). */
    public static boolean launch(World world, BlockPos base, boolean special) {
        if (IncursionManager.server() == null || !world.provider.isSurfaceWorld()
                || !IncursionManager.targetable()) {
            return false;
        }
        int dimension = world.provider.getDimension();
        flights.add(new int[]{now + 100, special ? 1 : 0, base.getX() + 1, base.getY() + 1, base.getZ() + 1,
                dimension});
        Network.CHANNEL.sendToDimension(new PacketMissile(base.getX() + 1, base.getY() + 1, base.getZ() + 1,
                special ? 1 : 0), dimension);
        // o planeta revida em metade das vezes
        if (RANDOM.nextBoolean()) {
            double angle = RANDOM.nextDouble() * Math.PI * 2, distance = 10 + RANDOM.nextInt(30);
            BlockPos column = new BlockPos(base.getX() + Math.cos(angle) * distance, 0,
                    base.getZ() + Math.sin(angle) * distance);
            if (world.isBlockLoaded(column)) {
                BlockPos ground = world.getHeight(column);
                flights.add(new int[]{now + 140, 2, ground.getX(), ground.getY(), ground.getZ(), dimension});
                Network.CHANNEL.sendToDimension(new PacketMissile(ground.getX(), ground.getY(), ground.getZ(), 2),
                        dimension);
            }
        }
        return true;
    }

    static void tick(MinecraftServer server) {
        now++;
        for (Iterator<int[]> it = flights.iterator(); it.hasNext(); ) {
            int[] f = it.next();
            if (now < f[0]) {
                continue;
            }
            it.remove();
            if (f[1] == 2) {
                land(server.getWorld(f[5]), new BlockPos(f[2], f[3], f[4]));
            } else {
                hit(server, f[1] == 1);
            }
        }
        if (leaving >= 0) {
            retreat(server);
        }
    }

    /** Míssil inimigo: 10% não explodem e podem ser reaproveitados. */
    private static void land(WorldServer world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        if (RANDOM.nextInt(10) == 0) {
            EntityItem item = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(ModContent.MISSILE_ARA));
            item.setNoDespawn();
            item.setGlowing(true);
            world.spawnEntity(item);
            say("Um míssil não explodiu!");
        } else {
            world.createExplosion(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3F, true);
        }
    }

    private static void hit(MinecraftServer server, boolean special) {
        if (!IncursionManager.targetable()) {
            return;
        }
        int seconds = special ? 20 : 10;
        RealityData data = RealityData.get(server);
        data.hits++;
        data.markDirty();
        if (data.hits >= HITS_TO_WIN) {
            save(server);
            return;
        }
        IncursionManager.delay(seconds * 20);
        say("Impacto atrasado em " + seconds + "s (" + data.hits + "/" + HITS_TO_WIN + ")");
    }

    private static void save(MinecraftServer server) {
        farewell = IncursionManager.saveWorld();
        leaving = 0;
        flights.clear();
    }

    private static void retreat(MinecraftServer server) {
        if (leaving == RETREAT) {
            farewell.exit = true;
            farewell.arrivalTicks = RETREAT;
            Network.CHANNEL.sendToAll(new PacketState(farewell));
            farewell.arrivalTicks = 0;
        } else if (leaving % 20 == 0 && leaving < RETREAT * 2) {
            farewell.retreatLeft = Math.max(0, RETREAT - leaving);
            Network.CHANNEL.sendToAll(new PacketState(farewell));
        }
        if (++leaving <= RETREAT * 2) {
            return;
        }
        leaving = -1;
        Network.CHANNEL.sendToAll(new PacketState(new IncursionState()));
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE,
                    new TextComponentString("§eYOU SAVED YOUR WORLD!")));
            reward(player);
        }
    }

    static void reward(EntityPlayerMP player) {
        Advancement advancement = player.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation("incursion", "survived"));
        if (advancement != null && !player.getAdvancements().getProgress(advancement).isDone()) {
            player.getAdvancements().grantCriterion(advancement, "saved");
            Network.CHANNEL.sendTo(new PacketMissile(0, 0, 0, 3), player);
        }
    }
}
