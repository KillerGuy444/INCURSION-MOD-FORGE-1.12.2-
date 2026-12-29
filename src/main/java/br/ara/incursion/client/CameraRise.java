package br.ara.incursion.client;

import br.ara.incursion.network.IncursionState;
import br.ara.incursion.util.PlanetPath;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityArmorStand;

/** Câmera que sai dos olhos do jogador, sobe até o céu e se vira para o planeta. */
final class CameraRise {
    private static EntityArmorStand camera;
    private static boolean previousHideGui;

    private CameraRise() {}

    static boolean active() {
        return camera != null;
    }

    static void stop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (camera == null) {
            return;
        }
        if (mc.player != null) {
            mc.setRenderViewEntity(mc.player);
        }
        mc.gameSettings.hideGUI = previousHideGui;
        camera = null;
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    static void tick(IncursionState s) {
        Minecraft mc = Minecraft.getMinecraft();
        if (s.phase != IncursionState.Phase.CINEMATIC || s.elapsedTicks >= PlanetPath.INTRO
                || mc.player == null || mc.world == null || (camera != null && camera.world != mc.world)) {
            stop();
            return;
        }
        boolean first = camera == null;
        if (first) {
            camera = new EntityArmorStand(mc.world);
            previousHideGui = mc.gameSettings.hideGUI;
            mc.gameSettings.hideGUI = true;
        }
        int t = s.elapsedTicks;
        float face = mc.player.rotationYaw;
        double yawRad = Math.toRadians(face);
        double rise = smooth((t - 30) / 85.0);
        // começa bem perto dos olhos, olhando para eles
        double distance = 0.75 + 1.2 * smooth(t / 30.0) + 25 * rise;
        double x = mc.player.posX - Math.sin(yawRad) * distance;
        double y = mc.player.posY + mc.player.getEyeHeight() + 170 * rise * rise;
        double z = mc.player.posZ + Math.cos(yawRad) * distance;
        float yaw = face + 180;
        float pitch = (float) (80 * smooth((t - 30) / 55.0));
        // no alto, vira para o planeta
        double turn = smooth((t - 100) / 35.0);
        float target = s.visual == null ? 225 : s.visual.spaceAzimuth;
        float difference = ((target - yaw) % 360 + 540) % 360 - 180;
        yaw += difference * turn;
        pitch += (-30 - pitch) * turn;

        double feet = y - camera.getEyeHeight();
        if (first) {
            camera.setPositionAndRotation(x, feet, z, yaw, pitch);
        }
        camera.prevPosX = camera.lastTickPosX = camera.posX;
        camera.prevPosY = camera.lastTickPosY = camera.posY;
        camera.prevPosZ = camera.lastTickPosZ = camera.posZ;
        camera.prevRotationYaw = camera.rotationYaw;
        camera.prevRotationPitch = camera.rotationPitch;
        camera.posX = x;
        camera.posY = feet;
        camera.posZ = z;
        camera.rotationYaw = camera.prevRotationYaw + (((yaw - camera.prevRotationYaw) % 360 + 540) % 360 - 180);
        camera.rotationPitch = pitch;
        camera.rotationYawHead = camera.prevRotationYawHead = camera.rotationYaw;
        if (mc.getRenderViewEntity() != camera) {
            mc.setRenderViewEntity(camera);
        }
    }

    /** O jogador continua aparecendo enquanto a câmera se afasta. */
    static void drawPlayer(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (camera != null && mc.player != null) {
            mc.getRenderManager().renderEntityStatic(mc.player, partialTicks, false);
        }
    }
}
