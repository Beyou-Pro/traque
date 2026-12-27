package dev.wyverncraft.client.camera;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.aim.ClientAims;
import dev.wyverncraft.client.aim.PartWheel;
import dev.wyverncraft.client.rules.CameraSettings;
import dev.wyverncraft.client.rules.Following;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.combat.Knockdowns;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jetbrains.annotations.Nullable;

/** Turns the view towards the part aimed at, when the settings ask for it. It turns the player, as the mouse does. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class PartFollower {
    /** The view never climbs nor dives further than this by itself: right under a head it would only see the sky. */
    private static final float HIGHEST = -30, LOWEST = 40;
    /** Degrees for each unit of {@code Entity.turn}. */
    private static final double DEGREES = 0.15;

    private static final Following FOLLOWING = new Following();
    private static long lastFrame;

    private PartFollower() {}

    @Nullable
    private static Aims.Target target() {
        var mc = Minecraft.getInstance();
        boolean able = mc.player != null && CameraConfig.get().follow() != CameraSettings.Follow.NO && mc.screen == null && HuntingCamera.isHunting()
                && mc.getCameraEntity() == mc.player && mc.player.isAlive() && !Knockdowns.isDown(mc.player);
        return able ? Aims.of(mc.player) : null;
    }

    /** After the wheel, which takes the mouse for itself. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onTurn(CalculatePlayerTurnEvent event) {
        var mc = Minecraft.getInstance();
        double x = mc.mouseHandler.getXVelocity(), y = mc.mouseHandler.getYVelocity();
        if (PartWheel.isOpen() || target() == null) {
            return;
        }
        if (CameraConfig.get().follow() == CameraSettings.Follow.LOCKED) {
            double pace = PartWheel.pace(event.getMouseSensitivity()) * DEGREES;
            if (x != 0 || y != 0) {
                FOLLOWING.shift(x * pace, y * pace * (mc.options.invertYMouse().get() ? -1 : 1));
            }
            PartWheel.stopTurning(event);
        } else if (x != 0 || y != 0) {
            FOLLOWING.touched();
        }
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Pre event) {
        long now = Util.getNanos();
        double seconds = Mth.clamp((now - lastFrame) / 1e9, 0, 0.1);
        lastFrame = now;
        var mc = Minecraft.getInstance();
        Aims.Target target = target();
        if (target == null) {
            FOLLOWING.forget();
            return;
        }
        if (PartWheel.isOpen() || mc.isPaused()) {
            FOLLOWING.touched();
            return;
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 way = ClientAims.middle(target.boxes().getFirst(), event.getPartialTick().getGameTimeDeltaPartialTick(false)).subtract(camera.getPosition());
        var player = mc.player;
        // From what the camera sees without the dips of a blow.
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - player.getYRot());
        float seen = player.getXRot() + HuntingCamera.tilt(player.getXRot());
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) - seen;
        double[] turn = FOLLOWING.turn(CameraConfig.get().follow(), yaw, pitch, seconds);
        double tilted = Mth.clamp(player.getXRot() + turn[1], Math.min(HIGHEST, player.getXRot()), Math.max(LOWEST, player.getXRot())) - player.getXRot();
        player.turn(turn[0] / DEGREES, tilted / DEGREES);
    }
}
