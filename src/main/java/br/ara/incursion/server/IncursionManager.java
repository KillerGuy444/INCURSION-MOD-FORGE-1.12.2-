package br.ara.incursion.server;

import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.IncursionState.Phase;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketRegisterDimension;
import br.ara.incursion.network.PacketState;
import br.ara.incursion.util.RealityCode;
import br.ara.incursion.util.TimeParser;
import br.ara.incursion.world.ModDimensions;
import br.ara.incursion.world.RealityWorldProvider;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Autoridade do evento: só o servidor decide fases e tempos. */
public class IncursionManager {
    private static MinecraftServer server;
    private static IncursionState state = new IncursionState();
    private static final Map<UUID, Vec3d> anchors = new HashMap<>();
    private static final Set<Integer> registered = new HashSet<>();
    private static int tickCounter;

    public static void onServerStarting(MinecraftServer s) {
        server = s;
        state = new IncursionState();
        anchors.clear();
        for (int dimension : RealityData.get(s).dimensions()) {
            ModDimensions.register(dimension);
            registered.add(dimension);
        }
    }

    public static void onServerStopped() {
        for (int dimension : registered) {
            if (DimensionManager.isDimensionRegistered(dimension)) {
                DimensionManager.unregisterDimension(dimension);
            }
        }
        registered.clear();
        anchors.clear();
        state = new IncursionState();
        server = null;
    }

    public static IncursionState state() {
        return state;
    }

    public static boolean active() {
        return state.phase != Phase.IDLE;
    }

    public static void start(String codeA, String codeB, int seconds) {
        // Gera o mundo de destino agora, para não travar o jogo no clímax.
        registered.add(RealityTransfer.prepare(server));
        state = new IncursionState();
        state.phase = Phase.COUNTDOWN;
        state.codeA = codeA;
        state.codeB = codeB;
        state.totalTicks = state.remainingTicks = seconds * 20;
        state.cinematicTicks = IncursionConfig.get().cinematicSeconds * 20;
        refreshVisuals();
        broadcast();
    }

    public static void refreshVisuals() {
        IncursionConfig config = IncursionConfig.get();
        state.visual = config.visual;
        if (active()) {
            state.styleA = config.styleFor(state.codeA);
            state.styleB = config.styleFor(state.codeB);
            broadcast();
        }
    }

    public static void force() {
        if (state.phase == Phase.COUNTDOWN) {
            beginCinematic();
        }
    }

    public static void cancel() {
        resetAuto();
        if (active()) {
            setStorm(false);
        }
        state = new IncursionState();
        anchors.clear();
        broadcast();
    }

    private static void beginCinematic() {
        state.phase = Phase.CINEMATIC;
        state.remainingTicks = 0;
        state.elapsedTicks = 0;
        state.cinematicTicks = IncursionConfig.get().cinematicSeconds * 20;
        anchors.clear();
        broadcast();
    }

    private static void finish() {
        RealityData data = RealityData.get(server);
        int target = RealityTransfer.prepare(server);
        data.current = target;
        data.prepared = 0;
        data.epoch++;
        data.currentCode = state.codeB;
        data.markDirty();
        morning();
        resetAuto();

        for (EntityPlayerMP player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            // Quem está morto é levado depois, no respawn.
            if (player.isEntityAlive()) {
                RealityTransfer.send(player, target, true);
            }
        }
        state.phase = Phase.OUTRO;
        broadcast();
        state = new IncursionState();
        anchors.clear();
    }

    private static long day() {
        return server.getWorld(0).getWorldTime() / 24000L;
    }

    /** Recomeça a contagem de dias e sorteia o próximo intervalo. */
    private static void resetAuto() {
        RealityData data = RealityData.get(server);
        int[] options = IncursionConfig.get().autoDays;
        int wait = options == null || options.length == 0 ? 3 : options[new Random().nextInt(options.length)];
        data.autoWaitDays = Math.max(1, wait);
        data.autoStartDay = day();
        data.markDirty();
    }

    /** Dias que faltam, ou -1 se a incursão automática está desligada. */
    public static long daysUntilAuto() {
        if (!IncursionConfig.get().autoIncursion) {
            return -1;
        }
        RealityData data = RealityData.get(server);
        // primeira vez, ou o relógio foi voltado com /time set
        if (data.autoWaitDays <= 0 || day() < data.autoStartDay) {
            resetAuto();
        }
        return Math.max(0, data.autoStartDay + data.autoWaitDays - day());
    }

    private static void checkAuto() {
        if (server.getPlayerList().getPlayers().isEmpty() || daysUntilAuto() != 0) {
            return;
        }
        IncursionConfig config = IncursionConfig.get();
        try {
            String saved = RealityData.get(server).currentCode;
            String mine = saved.isEmpty() ? RealityCode.display(config.defaultRealityA) : saved;
            List<String> others = new ArrayList<>();
            for (String key : config.realities.keySet()) {
                String code = RealityCode.display(key);
                if (!code.equalsIgnoreCase(mine)) {
                    others.add(code);
                }
            }
            String invader = others.isEmpty() ? RealityCode.display(config.defaultRealityB)
                    : others.get(new Random().nextInt(others.size()));
            start(mine, invader, TimeParser.parseSeconds(config.autoDuration));
            server.getPlayerList().sendMessage(
                    new TextComponentString("Incursão detectada: " + invader + " se aproxima!"));
        } catch (IllegalArgumentException e) {
            System.err.println("[Incursion] Automática não iniciada: " + e.getMessage());
            resetAuto();
        }
    }

    private static void setStorm(boolean on) {
        WorldServer overworld = server.getWorld(0);
        overworld.getWorldInfo().setCleanWeatherTime(0);
        overworld.getWorldInfo().setRaining(on);
        overworld.getWorldInfo().setThundering(on);
        overworld.getWorldInfo().setRainTime(on ? 6000 : 24000);
        overworld.getWorldInfo().setThunderTime(on ? 6000 : 24000);
    }

    /** Chuva, trovoada e raios apenas visuais (sem fogo nem dano). */
    private static void storm() {
        if (tickCounter % 20 == 0) {
            setStorm(true);
        }
        Random random = new Random();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            WorldServer world = player.getServerWorld();
            if (world.provider.isSurfaceWorld() && random.nextInt(30) == 0) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 20 + random.nextInt(50);
                int x = (int) Math.floor(player.posX + Math.cos(angle) * distance);
                int z = (int) Math.floor(player.posZ + Math.sin(angle) * distance);
                int y = world.getHeight(x, z);
                world.addWeatherEffect(new EntityLightningBolt(world, x, y, z, true));
            }
        }
    }

    private static void morning() {
        WorldServer overworld = server.getWorld(0);
        overworld.setWorldTime((overworld.getWorldTime() / 24000L + 1L) * 24000L);
        overworld.getWorldInfo().setRaining(false);
        overworld.getWorldInfo().setThundering(false);
    }

    private static void broadcast() {
        Network.CHANNEL.sendToAll(new PacketState(state));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || server == null) {
            return;
        }
        tickCounter++;
        if (state.phase == Phase.COUNTDOWN) {
            if (--state.remainingTicks <= 0) {
                beginCinematic();
            } else {
                if (state.visual != null && state.remainingTicks <= state.visual.stormSeconds * 20) {
                    storm();
                }
                if (tickCounter % 20 == 0) {
                    broadcast();
                }
            }
        } else if (state.phase == Phase.CINEMATIC) {
            holdPlayers();
            if (++state.elapsedTicks >= state.cinematicTicks) {
                finish();
            } else if (tickCounter % 20 == 0) {
                broadcast();
            }
        } else if (tickCounter % 20 == 0) {
            checkAuto();
            if (IncursionConfig.get().oldRealityIsDestroyed) {
                rescueFromOldReality();
            }
        }
    }

    /** Trava X e Z; a queda continua para ninguém ficar suspenso no ar. */
    private static void holdPlayers() {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            Vec3d anchor = anchors.computeIfAbsent(player.getUniqueID(), id -> player.getPositionVector());
            double dx = player.posX - anchor.x, dz = player.posZ - anchor.z;
            if (dx * dx + dz * dz > 0.04 || player.posY > anchor.y + 1.5) {
                player.connection.setPlayerLocation(anchor.x, Math.min(player.posY, anchor.y), anchor.z,
                        player.rotationYaw, player.rotationPitch);
            }
        }
    }

    /** Portal do Nether ou do End não devolve ninguém à realidade destruída. */
    private static void rescueFromOldReality() {
        RealityData data = RealityData.get(server);
        if (data.epoch == 0) {
            return;
        }
        for (EntityPlayerMP player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (player.dimension == 0 && player.isEntityAlive() && !player.isCreative() && !player.isSpectator()
                    && RealityTransfer.persisted(player).getInteger(RealityTransfer.EPOCH_TAG) == data.epoch) {
                RealityTransfer.send(player, data.current, false);
            }
        }
    }

    /** Quem estava offline ou morto no momento da incursão também é levado. */
    private static void catchUp(EntityPlayer entity) {
        if (!(entity instanceof EntityPlayerMP) || server == null) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) entity;
        server.addScheduledTask(() -> {
            RealityData data = RealityData.get(server);
            EntityPlayerMP live = server.getPlayerList().getPlayerByUUID(player.getUniqueID());
            if (live != null && live.isEntityAlive() && data.epoch > 0 && IncursionConfig.get().transferLateJoiners
                    && RealityTransfer.persisted(live).getInteger(RealityTransfer.EPOCH_TAG) < data.epoch) {
                RealityTransfer.send(live, data.current, true);
            }
        });
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (active()) {
            Network.CHANNEL.sendTo(new PacketState(state), player);
        }
        int current = RealityData.get(server).current;
        if (current != 0) {
            Network.CHANNEL.sendTo(new PacketRegisterDimension(current), player);
        }
        catchUp(player);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        catchUp(event.player);
    }

    /** Dormir nas novas realidades também avança o dia. */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.START && event.world instanceof WorldServer
                && event.world.provider instanceof RealityWorldProvider
                && ((WorldServer) event.world).areAllPlayersAsleep()) {
            morning();
        }
    }

    @SubscribeEvent
    public void onAttack(LivingAttackEvent event) {
        if (frozen() && event.getEntityLiving() instanceof EntityPlayerMP) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (frozen()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (frozen() && !event.getWorld().isRemote && event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    private static boolean frozen() {
        return server != null && state.phase == Phase.CINEMATIC;
    }
}
