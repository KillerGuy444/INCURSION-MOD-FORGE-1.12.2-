package br.ara.incursion.client;

import br.ara.incursion.content.ModContent;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.network.IncursionState.Phase;
import br.ara.incursion.util.PlanetPath;
import br.ara.incursion.util.TimeParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/** Estado no cliente, sons, HUD, céu e tremor de câmera. */
public class ClientIncursion {
    static final int OUTRO_LENGTH = 70;
    static IncursionState state = new IncursionState();
    static int outroTicks;
    /** Ticks restantes da quebra da realidade. */
    static int arrival;
    private static boolean timerOpen;

    public static void toggleTimer() {
        timerOpen = !timerOpen;
    }

    public static void missile(int x, int y, int z, int kind) {
        if (kind == 3) {
            Minecraft.getMinecraft().getToastGui().add(new SavedToast());
        } else {
            Missiles.add(x, y, z, kind);
        }
    }
    /** Ponto de impacto suavizado, para o planeta nunca pular no céu. */
    private static final double[] GROUND = new double[3];
    private static final double[] PREVIOUS = new double[3];
    private static boolean placed;

    static double[] ground(float partialTicks) {
        return new double[]{PREVIOUS[0] + (GROUND[0] - PREVIOUS[0]) * partialTicks,
                PREVIOUS[1] + (GROUND[1] - PREVIOUS[1]) * partialTicks,
                PREVIOUS[2] + (GROUND[2] - PREVIOUS[2]) * partialTicks};
    }

    private static void moveGround() {
        if (!state.hasImpact) {
            placed = false;
            return;
        }
        double[] target = {state.impactX, state.impactY, state.impactZ};
        for (int i = 0; i < 3; i++) {
            PREVIOUS[i] = placed ? GROUND[i] : target[i];
            GROUND[i] = PREVIOUS[i] + (target[i] - PREVIOUS[i]) * 0.03;
        }
        placed = true;
    }

    /** O planeta é sólido: quem chegar na superfície dele é empurrado para fora. */
    private static void solid(Minecraft mc) {
        if (state.phase != Phase.COUNTDOWN || !state.hasImpact || mc.player == null
                || mc.player.dimension != state.impactDim || state.remainingTicks > 0 || state.visual == null) {
            return;
        }
        double radius = state.visual.invaderSize;
        double dx = mc.player.posX - GROUND[0], dy = mc.player.posY - (GROUND[1] + radius);
        double dz = mc.player.posZ - GROUND[2];
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < radius + 3) {
            double flat = Math.sqrt(dx * dx + dz * dz) + 1e-6;
            mc.player.motionX += dx / flat * 0.4;
            mc.player.motionZ += dz / flat * 0.4;
        }
    }
    private static long clientTicks;
    private static StormMusic music;
    private static boolean musicDone;

    /** 0 sem tempestade; sobe até 1 em 5 segundos. */
    static float storm() {
        if (state.phase != Phase.COUNTDOWN || state.visual == null) {
            return 0;
        }
        int since = Math.min(state.visual.stormSeconds * 20 - state.remainingTicks,
                state.totalTicks - state.remainingTicks);
        return Math.max(0, Math.min(1, since / 100F));
    }

    private static void stopMusic() {
        if (music != null) {
            Minecraft.getMinecraft().getSoundHandler().stopSound(music);
            music = null;
        }
    }

    /** Começa o trecho de modo que ele termine no instante da colisão. */
    private static void tickMusic(Minecraft mc) {
        if (state.phase != Phase.COUNTDOWN || state.visual == null) {
            stopMusic();
            musicDone = false;
            return;
        }
        // o trecho termina no instante em que o planeta toca o chão
        int left = state.remainingTicks;
        // a música recomeça se o impacto for adiado para além do trecho
        if (left > state.visual.musicSeconds * 20 + 40) {
            stopMusic();
            musicDone = false;
        }
        if (left <= 0) {
            stopMusic();
        } else if (!musicDone && left <= state.visual.musicSeconds * 20) {
            musicDone = true;
            mc.getSoundHandler().stopSounds();
            music = new StormMusic(state.visual.musicVolume);
            mc.getSoundHandler().playSound(music);
        }
    }

    /** O vento puxa na direção do planeta. Aplicado no cliente para não causar "lag". */
    private static void wind(Minecraft mc) {
        float k = storm();
        if (k <= 0 || mc.player == null || mc.player.capabilities.isFlying || mc.player.isSpectator()) {
            return;
        }
        double az = Math.toRadians(state.visual.spaceAzimuth);
        double gust = 0.7 + 0.5 * Math.sin(clientTicks * 0.07) * Math.sin(clientTicks * 0.023);
        double force = state.visual.windStrength * k * gust * (mc.player.onGround ? 1 : 0.25);
        mc.player.motionX += -Math.sin(az) * force;
        mc.player.motionZ += Math.cos(az) * force;
    }

    /** A música do jogo não toca por cima da tempestade. */
    @SubscribeEvent
    public void onSound(PlaySoundEvent event) {
        if (storm() > 0 && event.getSound() != null && event.getSound().getCategory() == SoundCategory.MUSIC) {
            event.setResultSound(null);
        }
    }

    public static void apply(IncursionState incoming) {
        Phase old = state.phase;
        if (incoming.phase == Phase.OUTRO) {
            closeScreen();
            ClientEffects.clear();
            outroTicks = OUTRO_LENGTH;
            state = incoming;
            return;
        }
        // o pacote IDLE não interrompe o clarão final
        if (old == Phase.OUTRO && incoming.phase == Phase.IDLE) {
            return;
        }
        state = incoming;
        if (incoming.arrivalTicks > 0) {
            arrival = incoming.arrivalTicks;
        }
        if (old != incoming.phase) {
            if (incoming.phase == Phase.COUNTDOWN) {
                sound(SoundEvents.ENTITY_WITHER_SPAWN, 0.6F);
            } else if (incoming.phase == Phase.CINEMATIC) {
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5F);
                sound(SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.5F);
                Minecraft.getMinecraft().displayGuiScreen(new CinematicScreen());
            } else if (incoming.phase == Phase.IDLE) {
                ClientEffects.clear();
                closeScreen();
            }
        }
    }

    private static void closeScreen() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof CinematicScreen) {
            mc.displayGuiScreen(null);
        }
    }

    public static void floating(int x, int y, int z, int block) {
        ClientEffects.floating(x, y, z, block);
    }

    /** Aparência do planeta invasor. */
    static br.ara.incursion.config.PlanetStyle invader(IncursionState s) {
        if (s.visual == null || !s.visual.invaderLooksLikeEarth) {
            return s.styleB;
        }
        br.ara.incursion.config.PlanetStyle earth = new br.ara.incursion.config.PlanetStyle("terra", "#4FA8FF");
        earth.sizeMultiplier = s.styleB.sizeMultiplier;
        return earth;
    }

    public static void strike(int x, int y, int z) {
        ClientEffects.strike(x, y, z);
    }

    /** 0 no início da contagem, 1 no zero. */
    static double progress(float partialTicks) {
        if (state.totalTicks <= 0) {
            return 0;
        }
        double done = state.totalTicks - state.remainingTicks + partialTicks;
        return Math.max(0, Math.min(1, done / state.totalTicks));
    }

    private static void sound(SoundEvent sound, float pitch) {
        float configured = state.visual == null ? 1 : state.visual.soundPitch;
        Minecraft.getMinecraft().getSoundHandler()
                .playSound(PositionedSoundRecord.getMasterRecord(sound, pitch * configured));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || mc.world == null || mc.isGamePaused()) {
            return;
        }
        clientTicks++;
        Missiles.tick();
        if (state.retreatLeft > 0) {
            state.retreatLeft--;
        }
        moveGround();
        StormWind.tick(storm(), state.visual == null ? 225 : state.visual.spaceAzimuth);
        solid(mc);
        if (arrival > 0) {
            int since = SkyRenderer.ARRIVAL - arrival;
            if (state.exit) {
                // saída: sem rachaduras, só o buraco se abrindo e fechando
                if (since == 2) {
                    sound(SoundEvents.BLOCK_PORTAL_TRIGGER, 0.6F);
                }
            } else if (since < 140 && since % 10 == 2) {
                sound(SoundEvents.BLOCK_GLASS_BREAK, 0.5F + (since % 7) * 0.08F);
            } else if (since == 150) {
                sound(SoundEvents.BLOCK_GLASS_BREAK, 0.5F);
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5F);
                sound(SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.5F);
            } else if (since == 190) {
                sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 0.5F);
            }
            arrival--;
        }
        tickMusic(mc);
        wind(mc);
        if (state.phase == Phase.COUNTDOWN) {
            state.remainingTicks = Math.max(-PlanetPath.AFTER, state.remainingTicks - 1);
            double p = progress(0);
            int interval = (int) (200 - 160 * p);
            if (clientTicks % Math.max(1, interval) == 0) {
                sound(SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.5F + (float) p * 0.4F);
            }
            ClientEffects.tick(state);
        } else if (state.phase == Phase.CINEMATIC) {
            state.elapsedTicks++;
            if (state.elapsedTicks == PlanetPath.INTRO + (int) ((state.cinematicTicks - PlanetPath.INTRO) * CinematicScreen.CONTACT)) {
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5F);
                sound(SoundEvents.ENTITY_LIGHTNING_THUNDER, 0.6F);
            }
            if (state.elapsedTicks == PlanetPath.INTRO + (int) ((state.cinematicTicks - PlanetPath.INTRO) * CinematicScreen.EXPLODE)) {
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5F);
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.8F);
            }
            if (state.elapsedTicks == PlanetPath.INTRO + (int) ((state.cinematicTicks - PlanetPath.INTRO) * CinematicScreen.GATHER)) {
                sound(SoundEvents.BLOCK_PORTAL_TRIGGER, 0.6F);
            }
            if (!(mc.currentScreen instanceof CinematicScreen)) {
                mc.displayGuiScreen(new CinematicScreen());
            }
        } else if (state.phase == Phase.OUTRO) {
            if (--outroTicks <= 0) {
                state = new IncursionState();
            }
        }
    }

    @SubscribeEvent
    public void onWorldRender(RenderWorldLastEvent event) {
        if (state.phase == Phase.COUNTDOWN || (state.phase == Phase.IDLE && state.looming)
                ) {
            SkyRenderer.render(state, event.getPartialTicks());
        }
        net.minecraft.entity.Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer != null) {
            float pt = event.getPartialTicks();
            double eye = viewer.getEyeHeight();
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, eye, 0);
            GlStateManager.disableFog();
            Missiles.render(viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * pt,
                    viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * pt + eye,
                    viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * pt, pt);
            GlStateManager.enableFog();
            GlStateManager.popMatrix();
        }
    }

    @SubscribeEvent
    public void onFog(EntityViewRenderEvent.FogColors event) {
        if (state.phase != Phase.COUNTDOWN || state.visual == null) {
            return;
        }
        float storm = storm();
        float[] c = PlanetMesh.rgb(storm > 0 ? state.visual.stormSkyColor : state.visual.skyTintColor);
        float k = Math.max((float) progress(0) * state.visual.skyTintStrength, storm);
        event.setRed(event.getRed() + (c[0] - event.getRed()) * k);
        event.setGreen(event.getGreen() + (c[1] - event.getGreen()) * k);
        event.setBlue(event.getBlue() + (c[2] - event.getBlue()) * k);
    }

    @SubscribeEvent
    public void onCamera(EntityViewRenderEvent.CameraSetup event) {
        double time = clientTicks + event.getRenderPartialTicks();
        if (arrival > 0 && state.visual != null && !state.exit) {
            // tremor enquanto a realidade se quebra
            float quake = (float) (Math.max(0, 1 - Math.abs(SkyRenderer.ARRIVAL - arrival - 185) / 45.0) * 1.2 * state.visual.cameraShake);
            event.setYaw(event.getYaw() + (float) Math.sin(time * 2.6) * quake);
            event.setPitch(event.getPitch() + (float) Math.sin(time * 3.3) * quake * 0.7F);
            event.setRoll(event.getRoll() + (float) Math.sin(time * 1.9) * quake);
        }
        if (state.phase != Phase.COUNTDOWN || state.visual == null) {
            return;
        }
        // tremores só na segunda metade, cada vez mais fortes
        double k = Math.max(0, progress(0) - 0.5) * 2;
        double hit = state.collided ? 0.35 : 0;
        float amount = (float) ((k * k * 0.25 + hit) * state.visual.cameraShake);
        event.setYaw(event.getYaw() + (float) Math.sin(time * 2.3) * amount);
        event.setPitch(event.getPitch() + (float) Math.sin(time * 3.1) * amount * 0.7F);
        event.setRoll(event.getRoll() + (float) Math.sin(time * 1.7) * amount);
    }

    private static boolean carries(Minecraft mc) {
        for (net.minecraft.item.ItemStack stack : mc.player.inventory.mainInventory) {
            if (stack.getItem() == ModContent.TIMER) {
                return true;
            }
        }
        return mc.player.getHeldItemOffhand().getItem() == ModContent.TIMER;
    }

    private static void centered(FontRenderer font, String text, int y, int color) {
        font.drawStringWithShadow(text, -font.getStringWidth(text) / 2F, y, color);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || mc.player == null
                || state.phase == Phase.CINEMATIC) {
            return;
        }
        ScaledResolution res = new ScaledResolution(mc);
        int width = res.getScaledWidth();
        if (state.phase == Phase.OUTRO) {
            float flash = Math.min(1, outroTicks * 1.5F / OUTRO_LENGTH);
            if (flash > 0.02F) {
                Gui.drawRect(0, 0, width, res.getScaledHeight(), (int) (flash * 255) << 24 | 0xFFF4E0);
            }
            GlStateManager.color(1, 1, 1, 1);
            return;
        }
        boolean counting = state.phase == Phase.COUNTDOWN && state.visual != null;
        boolean waiting = state.phase == Phase.IDLE && state.looming && state.retreatFrom <= 0;
        if (counting) {
            int tint = (int) (progress(0) * state.visual.screenTintStrength * 255);
            if (tint > 3) {
                Gui.drawRect(0, 0, width, res.getScaledHeight(),
                        Math.min(255, tint) << 24 | color(state.visual.skyTintColor));
            }
        }
        FontRenderer font = mc.fontRenderer;
        boolean holding = mc.player.getHeldItemMainhand().getItem() == ModContent.TIMER
                || mc.player.getHeldItemOffhand().getItem() == ModContent.TIMER;
        String title = "Temporizador: sem sinal";
        String time = "--:--:--";
        if (counting || waiting) {
            title = "Incursion " + state.codeA + " e " + state.codeB;
            int seconds = counting ? Math.max(0, (state.remainingTicks + 19) / 20) : state.secondsLeft;
            time = String.format("%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }
        // o topo da tela só aparece para quem leva o Temporizador e o ligou
        GlStateManager.pushMatrix();
        GlStateManager.translate(width / 2F, 24, 0);
        if (timerOpen && (counting || waiting) && carries(mc)) {
            centered(font, title, 0, 0xFFFFFF);
            centered(font, time, 12, 0xFF5555);
        }
        if (counting && state.remainingTicks <= 1000 && state.remainingTicks > 800
                && state.remainingTicks / 10 % 2 == 0) {
            centered(font, "Foreign Object Entering The Atmosphere!", 26, 0xFF3333);
        }
        GlStateManager.popMatrix();
        if (holding) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(width / 2F, res.getScaledHeight() - 80, 0);
            centered(font, title, 0, 0x88DDFF);
            centered(font, time, 11, 0xFFFFFF);
            GlStateManager.popMatrix();
        }
        GlStateManager.color(1, 1, 1, 1);
    }

    private static int color(String hex) {
        float[] c = PlanetMesh.rgb(hex);
        return (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            state = new IncursionState();
            outroTicks = 0;
            arrival = 0;
            Missiles.clear();
            stopMusic();
            musicDone = false;
            ClientEffects.clear();
        });
    }
}
