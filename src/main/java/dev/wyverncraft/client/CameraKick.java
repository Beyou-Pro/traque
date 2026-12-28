package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.net.Impact;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** A short dip of the camera when our blade hits, and a slow tilt when we are thrown to the ground. Follows the "Distortion Effects" accessibility option. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class CameraKick {
    private static final int DURATION_TICKS = 5;
    private static final float DEGREES = 0.8f, DEGREES_PER_CHARGE = 0.6f;

    /** Our own fall, tick by tick: the view is thrown up, jolts down on landing, stays tilted, straightens up. */
    private static final float[] FALL_TICKS = {0, 7, 10, 12, 17, 26, 34, 44};
    private static final float[] FALL_PITCH = {0, -5, -3, 2.5f, 0, 0, 2, 0};
    private static final float[] FALL_ROLL = {0, 1, 1.5f, 4, 3, 3, -1.5f, 0};

    private static float strength;
    private static int ticksLeft;

    private CameraKick() {}

    public static void onImpact(Impact message) {
        if (!EffectsConfig.shakes()) {
            return;
        }
        strength = DEGREES + DEGREES_PER_CHARGE * message.charge();
        var player = Minecraft.getInstance().player;
        if (player != null) {
            strength *= WeaponLooks.of(player).shake(Combat.get(player).move());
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
        var mc = Minecraft.getInstance();
        float scale = mc.options.screenEffectScale().get().floatValue();
        if (mc.player != null && mc.options.getCameraType().isFirstPerson() && Combat.get(mc.player).stance() == Stance.DOWNED) {
            var state = Combat.get(mc.player);
            float ticks = state.handling().fall(state.ticks() + (float) event.getPartialTick());
            event.setPitch(event.getPitch() + scale * at(FALL_PITCH, ticks));
            event.setRoll(event.getRoll() + scale * at(FALL_ROLL, ticks));
        }
        if (ticksLeft == 0) {
            return;
        }
        float left = Math.max(0, ticksLeft - (float) event.getPartialTick()) / DURATION_TICKS;
        float kick = strength * left * left * scale;
        event.setPitch(event.getPitch() + kick);
        event.setRoll(event.getRoll() + kick / 2);
    }

    private static float at(float[] curve, float ticks) {
        int next = 1;
        while (next < curve.length - 1 && ticks > FALL_TICKS[next]) {
            next++;
        }
        float t = Mth.clamp((ticks - FALL_TICKS[next - 1]) / (FALL_TICKS[next] - FALL_TICKS[next - 1]), 0, 1);
        return Mth.lerp((float) Mth.smoothstep(t), curve[next - 1], curve[next]);
    }
}
