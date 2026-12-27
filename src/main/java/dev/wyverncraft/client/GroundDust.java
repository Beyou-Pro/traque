package dev.wyverncraft.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;

/** What something heavy raises when it lands. */
public final class GroundDust {
    private static final Vec3 TAN = new Vec3(0.72, 0.66, 0.56);

    private GroundDust() {}

    /** Client side. A ring of crumbs and dust from the ground under this point, at the height of the feet of the entity. */
    public static void burst(LivingEntity source, double x, double z, int count) {
        var level = source.level();
        var below = BlockPos.containing(x, source.getY() - 0.2, z);
        var ground = level.getBlockState(below);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        var crumbs = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        var color = Vec3.fromRGB24(ground.getMapColor(level, below).col).lerp(TAN, 0.8).toVector3f();
        var cloud = new DustParticleOptions(color, 2.2f);
        var random = source.getRandom();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count, speed = 0.6 + random.nextDouble() * 0.6;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            level.addParticle(crumbs, x + dx * 0.5, source.getY() + 0.1, z + dz * 0.5, dx * speed * 3, 1.5 + random.nextDouble() * 2, dz * speed * 3);
            if (i % 2 == 0) {
                level.addParticle(cloud, x + dx * speed, source.getY() + 0.15, z + dz * speed, dx, 0.3, dz);
            }
        }
    }
}
