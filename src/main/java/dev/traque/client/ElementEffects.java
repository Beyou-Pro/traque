package dev.traque.client;

import dev.traque.damage.rules.Element;
import dev.traque.net.ElementImpact;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What flies off when an elemental blade hits. Short and small, so that the monster stays visible. */
public final class ElementEffects {
    private static final ParticleOptions SHARDS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
    private static final ParticleOptions DROPS = dust(Element.WATER, 0.8f), SPARKS = dust(Element.THUNDER, 0.6f), GLOOM = dust(Element.VOID, 0.9f);

    private ElementEffects() {}

    private static ParticleOptions dust(Element element, float size) {
        return new DustParticleOptions(Vec3.fromRGB24(ElementColors.of(element)).toVector3f(), size);
    }

    /** Runs on the client thread. */
    public static void play(ElementImpact impact) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Vec3 at = impact.at();
        int count = impact.strong() ? 2 : 1;
        float force = impact.strong() ? 1.5f : 1;
        switch (impact.element()) {
            case FIRE -> {
                burst(level, ParticleTypes.FLAME, at, 6 * count, 0.07f * force, 0.03f);
                burst(level, ParticleTypes.SMALL_FLAME, at, 5 * count, 0.11f * force, 0.05f);
                if (impact.strong()) {
                    burst(level, ParticleTypes.LAVA, at, 1, 0, 0);
                }
            }
            case WATER -> {
                burst(level, ParticleTypes.SPLASH, at, 12 * count, 0.25f * force, 0.15f);
                burst(level, DROPS, at, 5 * count, 0.4f * force, 0.1f);
                burst(level, ParticleTypes.BUBBLE_POP, at, 3 * count, 0.06f * force, 0.02f);
            }
            case THUNDER -> {
                burst(level, ParticleTypes.ELECTRIC_SPARK, at, 10 * count, 0.9f * force, 0);
                burst(level, SPARKS, at, 4 * count, 0.6f * force, 0);
            }
            case ICE -> {
                burst(level, ParticleTypes.SNOWFLAKE, at, 7 * count, 0.09f * force, 0.03f);
                burst(level, SHARDS, at, 7 * count, 0.15f * force, 0.1f);
            }
            case VOID -> {
                burst(level, ParticleTypes.REVERSE_PORTAL, at, 12 * count, 0.16f * force, 0);
                burst(level, GLOOM, at, 4 * count, 0.9f * force, 0);
            }
        }
    }

    /** Particles that leave the impact in every direction. */
    private static void burst(Level level, ParticleOptions particle, Vec3 at, int count, float speed, float up) {
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double x = random.nextGaussian(), y = random.nextGaussian(), z = random.nextGaussian();
            double length = Math.sqrt(x * x + y * y + z * z) + 1e-4, reach = speed * (0.5 + random.nextDouble()) / length;
            level.addParticle(particle, at.x + x / length * 0.2, at.y + y / length * 0.2, at.z + z / length * 0.2,
                    x * reach, y * reach + up, z * reach);
        }
    }
}
