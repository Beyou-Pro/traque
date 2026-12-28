package dev.wyverncraft.client;

import dev.wyverncraft.damage.ElementColors;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.net.ElementImpact;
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
    private static final ParticleOptions DROPS = dust(Element.WATER, 0.8f), SPARKS = dust(Element.THUNDER, 0.6f),
            FROST = dust(Element.ICE, 0.6f), GLOOM = dust(Element.VOID, 0.9f);

    /** Closer than this to the eyes of the player, in blocks, ordinary particles would fill the screen. */
    private static final double NEAR = 3, NEAREST = 1.2;

    private ElementEffects() {}

    private static ParticleOptions dust(Element element, float size) {
        return new DustParticleOptions(Vec3.fromRGB24(ElementColors.of(element)).toVector3f(), size);
    }

    /** Runs on the client thread. */
    public static void play(ElementImpact impact) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 at = impact.at();
        if (mc.options.getCameraType().isFirstPerson()) {
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
            if (at.closerThan(eye, NEAR)) {
                playNear(mc, impact.element(), at, eye, impact.strong() ? 8 : 5);
                return;
            }
        }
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

    /** Fewer and smaller particles, around the line of sight and never towards the eyes. */
    private static void playNear(Minecraft mc, Element element, Vec3 at, Vec3 eye, int count) {
        ParticleOptions particle = switch (element) {
            case FIRE -> ParticleTypes.SMALL_FLAME;
            case WATER -> DROPS;
            case THUNDER -> SPARKS;
            case ICE -> FROST;
            case VOID -> GLOOM;
        };
        // Dust slows its particles down by ten.
        double speed = particle instanceof DustParticleOptions ? 0.9 : 0.06;
        Vec3 ahead = at.subtract(eye).normalize();
        Vec3 right = Vec3.directionFromRotation(0, mc.gameRenderer.getMainCamera().getYRot() + 90), up = right.cross(ahead);
        double distance = Math.max(NEAREST, at.distanceTo(eye) - 0.2);
        RandomSource random = mc.level.random;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * (i + random.nextDouble()) / count;
            Vec3 aside = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 from = eye.add(ahead.scale(distance)).add(aside.scale(0.3 + random.nextDouble() * 0.2));
            Vec3 move = aside.scale(speed * (0.5 + random.nextDouble()));
            mc.level.addParticle(particle, from.x, from.y, from.z, move.x, move.y, move.z);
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
