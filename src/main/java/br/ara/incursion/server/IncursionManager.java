package br.ara.incursion.server;

import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.config.VisualSettings;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.IncursionState.Phase;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketRegisterDimension;
import br.ara.incursion.network.PacketState;
import br.ara.incursion.network.PacketFloat;
import br.ara.incursion.util.PlanetPath;
import br.ara.incursion.util.RealityCode;
import br.ara.incursion.util.TimeParser;
import br.ara.incursion.world.ModDimensions;
import br.ara.incursion.world.RealityWorldProvider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.util.SoundCategory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Autoridade do evento: só o servidor decide fases e tempos. */
public class IncursionManager {
    private static MinecraftServer server;
    private static IncursionState state = new IncursionState();
    private static final Set<Integer> registered = new HashSet<>();
    private static int tickCounter;

    public static void onServerStarting(MinecraftServer s) {
        server = s;
        state = new IncursionState();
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
        MissileControl.reset();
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
        ImpactEffects.reset();
        state.hits = RealityData.get(server).missileHits;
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

    /** Pula para poucos segundos antes do planeta tocar o chão. */
    /** Pula para 5 segundos antes do impacto. */
    public static void force() {
        if (state.phase == Phase.COUNTDOWN && state.remainingTicks > 100) {
            state.remainingTicks = 100;
            broadcast();
        }
    }

    private static void chooseImpact() {
        if (!state.hasImpact) {
            anchor(true);
            copyAnchor(state);
            if (state.hasImpact) {
                broadcast();
            }
        }
    }

    public static void cancel() {
        resetAuto();
        if (active()) {
            setStorm(false);
        }
        state = new IncursionState();
        ImpactEffects.reset();
        broadcast();
    }

    private static void finish() {
        RealityData data = RealityData.get(server);
        int target = RealityTransfer.prepare(server);
        data.current = target;
        data.prepared = 0;
        data.epoch++;
        data.currentCode = "";
        data.warWorld = true;
        data.markDirty();
        morning();
        resetAuto();

        for (EntityPlayerMP player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            // Quem está morto é levado depois, no respawn.
            if (player.isEntityAlive()) {
                RealityTransfer.send(player, target, true);
                player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE,
                        new TextComponentString("§fMundo Bélico")));
            }
        }
        state.phase = Phase.OUTRO;
        broadcast();
        state = new IncursionState();
    }

    /** Recomeça o ciclo secreto: sorteia quantos dias até a incursão. */
    private static void resetAuto() {
        RealityData data = RealityData.get(server);
        int[] options = IncursionConfig.get().autoDays;
        int wait = options == null || options.length == 0 ? 3 : options[new Random().nextInt(options.length)];
        data.autoWaitDays = Math.max(1, wait);
        data.cycleTicks = 0;
        data.appeared = false;
        data.invader = "";
        data.anchored = false;
        data.missileHits = 0;
        data.markDirty();
    }

    private static String currentCode() {
        String saved = RealityData.get(server).currentCode;
        return saved.isEmpty() ? RealityCode.display(IncursionConfig.get().defaultRealityA) : saved;
    }

    private static String pickInvader() {
        IncursionConfig config = IncursionConfig.get();
        List<String> others = new ArrayList<>();
        for (String key : config.realities.keySet()) {
            String code = RealityCode.display(key);
            if (!code.equalsIgnoreCase(currentCode())) {
                others.add(code);
            }
        }
        return others.isEmpty() ? RealityCode.display(config.defaultRealityB)
                : others.get(new Random().nextInt(others.size()));
    }

    /** Fixa no chão o ponto que o planeta vai atingir, a nordeste do jogador. */
    private static void anchor(boolean force) {
        RealityData data = RealityData.get(server);
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            WorldServer world = player.getServerWorld();
            if (!world.provider.isSurfaceWorld()) {
                continue;
            }
            double dx = data.anchorX - player.posX, dz = data.anchorZ - player.posZ;
            // só muda se o jogador for muito longe; perto disso o planeta fica parado no mundo
            if (!force && data.anchored && data.anchorDim == player.dimension && dx * dx + dz * dz < 600 * 600) {
                return;
            }
            double az = Math.toRadians(IncursionConfig.get().visual.spaceAzimuth);
            double offset = IncursionConfig.get().visual.invaderOffset;
            BlockPos column = new BlockPos(player.posX - Math.sin(az) * offset, 0,
                    player.posZ + Math.cos(az) * offset);
            int ground = world.isBlockLoaded(column) ? world.getHeight(column).getY() : 0;
            data.anchorX = column.getX();
            data.anchorY = ground > 0 ? ground : (int) player.posY;
            data.anchorZ = column.getZ();
            data.anchorDim = player.dimension;
            data.anchored = true;
            data.markDirty();
            return;
        }
    }

    private static void copyAnchor(IncursionState s) {
        RealityData data = RealityData.get(server);
        s.hasImpact = data.anchored;
        s.impactX = data.anchorX;
        s.impactY = data.anchorY;
        s.impactZ = data.anchorZ;
        s.impactDim = data.anchorDim;
    }

    /** Estado "o planeta está no céu", enviado enquanto a contagem não começa. */
    private static IncursionState loomingState(int arrival) {
        RealityData data = RealityData.get(server);
        IncursionConfig config = IncursionConfig.get();
        anchor(false);
        IncursionState s = new IncursionState();
        s.looming = true;
        s.arrivalTicks = arrival;
        s.visual = config.visual;
        s.codeB = data.invader;
        s.styleB = config.styleFor(data.invader);
        long appearAt = Math.max(5, config.autoAppearSeconds) * 20L;
        s.loomProgress = (float) Math.max(0, Math.min(1,
                (data.cycleTicks - appearAt) / (Math.max(1, data.autoWaitDays) * 24000.0)));
        s.codeA = currentCode();
        s.etaTicks = Math.max(0, appearAt + Math.max(1, data.autoWaitDays) * 24000L - data.cycleTicks);
        s.hits = data.missileHits;
        copyAnchor(s);
        return s;
    }

    private static boolean looming() {
        RealityData data = RealityData.get(server);
        return !active() && data.appeared && !data.warWorld && IncursionConfig.get().autoIncursion;
    }

    /** Conta o tempo jogado (dormir não adianta): surgimento aos 2 minutos, choque N dias depois. */
    private static void tickCycle() {
        IncursionConfig config = IncursionConfig.get();
        if (!config.autoIncursion || locked() || server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        RealityData data = RealityData.get(server);
        if (data.autoWaitDays <= 0) {
            resetAuto();
        }
        // antes do surgimento conta o tempo jogado; depois, o tempo do jogo (inclui /time add e sono)
        WorldServer overworld = server.getWorld(0);
        long now = overworld.getWorldTime();
        long passed = 1;
        if (data.appeared && data.lastWorldTime > 0 && overworld.getGameRules().getBoolean("doDaylightCycle")) {
            passed = Math.max(0, now - data.lastWorldTime);
        }
        data.lastWorldTime = now;
        data.cycleTicks += passed;
        if (tickCounter % 20 == 0) {
            data.markDirty();
        }
        try {
            long appearAt = Math.max(5, config.autoAppearSeconds) * 20L;
            if (!data.appeared) {
                if (data.cycleTicks >= appearAt) {
                    data.appeared = true;
                    data.cycleTicks = appearAt;
                    anchor(true);
                    data.invader = pickInvader();
                    data.markDirty();
                    Network.CHANNEL.sendToAll(new PacketState(loomingState(400)));
                }
                return;
            }
            int countdown = TimeParser.parseSeconds(config.autoDuration);
            if (data.cycleTicks >= appearAt + data.autoWaitDays * 24000L - countdown * 20L) {
                start(currentCode(), data.invader, countdown);
            } else if (tickCounter % 20 == 0) {
                Network.CHANNEL.sendToAll(new PacketState(loomingState(0)));
            }
        } catch (IllegalArgumentException e) {
            System.err.println("[Incursion] Automática não iniciada: " + e.getMessage());
            resetAuto();
        }
    }

    public static boolean invaderVisible() {
        return looming();
    }

    private static void setStorm(boolean on) {
        WorldServer overworld = server.getWorld(0);
        overworld.getWorldInfo().setCleanWeatherTime(0);
        overworld.getWorldInfo().setRaining(on);
        overworld.getWorldInfo().setThundering(on);
        overworld.getWorldInfo().setRainTime(on ? 6000 : 24000);
        overworld.getWorldInfo().setThunderTime(on ? 6000 : 24000);
    }

    private static void countdownEffects() {
        VisualSettings v = state.visual;
        chooseImpact();
        if (state.remainingTicks <= v.stormSeconds * 20) {
            if (tickCounter % 20 == 0) {
                setStorm(true);
            }
            ImpactEffects.lightning(server, v.destroyTerrain);
        }
        if (!state.hasImpact) {
            return;
        }
        WorldServer world = server.getWorld(state.impactDim);
        double toImpact = state.remainingTicks;
        if (toImpact > -100) {
            double rate = PlanetPath.fireRate(Math.max(0, toImpact) / 20);
            ImpactEffects.fireRain(server, rate, v.destroyTerrain, tickCounter);
        }
        if (toImpact <= 1200) {
            ImpactEffects.floatMobs(server, tickCounter);
        }
        // no último minuto antes do choque, o chão começa a flutuar
        if (v.destroyTerrain && toImpact > 0 && toImpact <= 1200) {
            ImpactEffects.levitate(server, Math.min(1, 1 - toImpact / 1200));
        }
        if (!state.collided && state.remainingTicks <= 0) {
            state.collided = true;
            state.collisionTicks = state.remainingTicks;
            world.playSound(null, new BlockPos(state.impactX, state.impactY, state.impactZ),
                    SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.WEATHER, 20F, 0.5F);
            broadcast();
        }
        if (v.destroyTerrain && state.collided) {
            ImpactEffects.destroy(world, state);
        }
    }

    private static void beginSpace() {
        state.phase = Phase.CINEMATIC;
        state.elapsedTicks = 0;
        state.cinematicTicks = PlanetPath.INTRO + Math.max(8, state.visual.spaceSeconds) * 20;
        broadcast();
    }

    /** O Mundo Bélico é a segunda chance: nele não acontece incursão. */
    public static boolean locked() {
        return RealityData.get(server).warWorld;
    }

    public static void unlock() {
        RealityData data = RealityData.get(server);
        data.warWorld = false;
        data.markDirty();
        resetAuto();
    }

    public static boolean planetPresent() {
        if (active()) {
            return state.phase == Phase.COUNTDOWN && state.repelTicks == 0 && state.remainingTicks > 0;
        }
        return looming();
    }

    /** Cada acerto atrasa o impacto; com 100 o planeta vai embora. */
    static void missileHit(boolean argos) {
        if (!planetPresent()) {
            return;
        }
        RealityData data = RealityData.get(server);
        int bonus = argos ? 400 : 200;
        data.missileHits++;
        // o atraso vale tanto para a contagem quanto para o ciclo de dias
        data.cycleTicks -= bonus;
        data.markDirty();
        if (active()) {
            state.remainingTicks += bonus;
            state.totalTicks += bonus;
            state.hits = data.missileHits;
        }
        server.getPlayerList().sendMessage(new TextComponentString(
                "Míssil no alvo! +" + bonus / 20 + "s (" + data.missileHits + "/100)"));
        if (data.missileHits >= 100) {
            repel();
        } else if (active()) {
            broadcast();
        } else {
            Network.CHANNEL.sendToAll(new PacketState(loomingState(0)));
        }
    }

    private static void repel() {
        if (!active()) {
            IncursionState sky = loomingState(0);
            sky.repelGap = (float) PlanetPath.loomingGap(sky.loomProgress);
            sky.looming = false;
            sky.phase = Phase.COUNTDOWN;
            sky.codeA = currentCode();
            sky.totalTicks = sky.remainingTicks = 24000;
            state = sky;
        } else {
            state.repelGap = (float) PlanetPath.gap(state.remainingTicks, state.totalTicks);
        }
        state.repelTicks = 400;
        setStorm(false);
        broadcast();
    }

    private static void saved() {
        net.minecraft.advancements.Advancement advancement = server.getAdvancementManager()
                .getAdvancement(new net.minecraft.util.ResourceLocation("incursion", "survived"));
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            player.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE,
                    new TextComponentString("§eYOU SAVED YOUR WORLD!")));
            if (advancement != null) {
                player.getAdvancements().grantCriterion(advancement, "saved");
            }
        }
        // o pacote de "salvo" mostra o aviso da conquista
        Network.CHANNEL.sendToAll(new PacketFloat(0, 0, 0, -5));
        resetAuto();
        ImpactEffects.reset();
        state = new IncursionState();
        broadcast();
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
        MissileControl.tick(server);
        if (state.repelTicks > 0) {
            if (--state.repelTicks == 0) {
                saved();
            } else if (tickCounter % 20 == 0) {
                broadcast();
            }
            return;
        }
        if (state.phase == Phase.IDLE) {
            tickCycle();
        }
        if (state.phase == Phase.COUNTDOWN) {
            if (--state.remainingTicks <= -PlanetPath.AFTER) {
                beginSpace();
                return;
            }
            countdownEffects();
            if (tickCounter % 20 == 0) {
                broadcast();
            }
        } else if (state.phase == Phase.CINEMATIC) {
            if (++state.elapsedTicks >= state.cinematicTicks) {
                finish();
            } else if (tickCounter % 20 == 0) {
                broadcast();
            }
        } else if (tickCounter % 20 == 0) {
            if (IncursionConfig.get().oldRealityIsDestroyed) {
                rescueFromOldReality();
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
        } else if (looming()) {
            Network.CHANNEL.sendTo(new PacketState(loomingState(0)), player);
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

    /** Mobs que flutuaram não se machucam ao voltar ao chão. */
    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntityLiving().getEntityData().getLong(ImpactEffects.FLOAT_TAG)
                >= event.getEntityLiving().world.getTotalWorldTime()) {
            event.setCanceled(true);
        }
    }

    /** Ninguém vê tela de morte por causa do evento. */
    @SubscribeEvent
    public void onAttack(LivingAttackEvent event) {
        if (server == null || state.phase == Phase.IDLE || state.visual == null
                || !(event.getEntityLiving() instanceof EntityPlayerMP)) {
            return;
        }
        if (state.phase == Phase.CINEMATIC) {
            event.setCanceled(true);
            return;
        }
        boolean impact = state.collided;
        boolean fire = state.remainingTicks <= 6000 && event.getSource().isFireDamage();
        if (impact || fire) {
            event.setCanceled(true);
        }
    }
}
