package dev.traque.client.dummy;

import dev.traque.beast.rules.SparringMove;
import dev.traque.dummy.SparringDummy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** What a sparring dummy does tick after tick on the client: waking up slowly, and raising dust where its weights land. */
final class SparringMotion {
    private static final float WAKE_PER_TICK = 1 / 14f;
    private static final int SLAM_LANDS = 25, CRUSH_LANDS = 41;

    private static final Vec3 DUST = new Vec3(0.72, 0.66, 0.56);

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

    /** A ring of crumbs and dust from the ground under this point, in blocks to the left and in front of the dummy. */
    private static void dust(SparringDummy dummy, double left, double forward, int count) {
        double yaw = Math.toRadians(dummy.yBodyRot);
        double x = dummy.getX() - Math.sin(yaw) * forward + Math.cos(yaw) * left;
        double z = dummy.getZ() + Math.cos(yaw) * forward + Math.sin(yaw) * left;
        var level = dummy.level();
        var below = BlockPos.containing(x, dummy.getY() - 0.2, z);
        var ground = level.getBlockState(below);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        var crumbs = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        var color = Vec3.fromRGB24(ground.getMapColor(level, below).col).lerp(DUST, 0.8).toVector3f();
        var cloud = new DustParticleOptions(color, 2.2f);
        var random = dummy.getRandom();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count, speed = 0.6 + random.nextDouble() * 0.6;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            level.addParticle(crumbs, x + dx * 0.5, dummy.getY() + 0.1, z + dz * 0.5, dx * speed * 3, 1.5 + random.nextDouble() * 2, dz * speed * 3);
            if (i % 2 == 0) {
                level.addParticle(cloud, x + dx * speed, dummy.getY() + 0.15, z + dz * speed, dx, 0.3, dz);
            }
        }
    }
}
