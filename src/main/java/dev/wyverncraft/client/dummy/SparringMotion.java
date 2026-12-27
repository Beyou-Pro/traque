package dev.wyverncraft.client.dummy;

import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.client.GroundDust;
import dev.wyverncraft.dummy.SparringDummy;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** What a sparring dummy does tick after tick on the client: waking up slowly, and raising dust where its weights land. */
final class SparringMotion {
    private static final float WAKE_PER_TICK = 1 / 14f;
    private static final int SLAM_LANDS = 25, CRUSH_LANDS = 41;

    private static final class Wake {
        float before, now;
    }

    private static final Map<SparringDummy, Wake> WAKES = new WeakHashMap<>();

    private SparringMotion() {}

    /** From 0, asleep, to 1. */
    static float awake(SparringDummy dummy, float partialTick) {
        Wake wake = WAKES.get(dummy);
        if (wake == null) {
            return dummy.isAwake() ? 1 : 0;
        }
        float t = Mth.lerp(partialTick, wake.before, wake.now);
        return t * t * (3 - 2 * t);
    }

    static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof SparringDummy dummy) || !dummy.level().isClientSide) {
            return;
        }
        Wake wake = WAKES.get(dummy);
        if (wake == null) {
            wake = new Wake();
            wake.now = dummy.isAwake() ? 1 : 0;
            WAKES.put(dummy, wake);
        }
        wake.before = wake.now;
        wake.now = Mth.approach(wake.now, dummy.isAwake() ? 1 : 0, WAKE_PER_TICK);

        int ticks = (int) dummy.moveTicks(0);
        if (dummy.move() == SparringMove.SLAM && ticks == SLAM_LANDS) {
            dust(dummy, 0.2, 2.7, 40);
        } else if (dummy.move() == SparringMove.CRUSH && ticks == CRUSH_LANDS) {
            dust(dummy, -0.7, 2.9, 50);
            dust(dummy, 0.7, 2.9, 50);
        }
    }

    private static void dust(SparringDummy dummy, double left, double forward, int count) {
        double yaw = Math.toRadians(dummy.yBodyRot);
        GroundDust.burst(dummy, dummy.getX() - Math.sin(yaw) * forward + Math.cos(yaw) * left,
                dummy.getZ() + Math.cos(yaw) * forward + Math.sin(yaw) * left, count);
    }
}
