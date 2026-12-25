package dev.traque.client;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.Swings;
import dev.traque.net.Impact;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** A short dip of the camera when our blade hits. Follows the "Distortion Effects" accessibility option. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
public final class CameraKick {
    private static final int DURATION_TICKS = 5;
    private static final float DEGREES = 0.8f, DEGREES_PER_CHARGE = 0.6f, MOUNTAINFALL = 1.6f;

    private static float strength;
    private static int ticksLeft;

    private CameraKick() {}

    public static void onImpact(Impact message) {
        strength = DEGREES + DEGREES_PER_CHARGE * message.charge();
        var player = Minecraft.getInstance().player;
        if (player != null && Swings.isMountainfall(Combat.get(player))) {
            strength *= MOUNTAINFALL;
        }
        ticksLeft = DURATION_TICKS;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (ticksLeft > 0) {
            ticksLeft--;
        }
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (ticksLeft == 0) {
            return;
        }
        float left = Math.max(0, ticksLeft - (float) event.getPartialTick()) / DURATION_TICKS;
        float kick = strength * left * left * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        event.setPitch(event.getPitch() + kick);
        event.setRoll(event.getRoll() + kick / 2);
    }
}
