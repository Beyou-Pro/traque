package dev.wyverncraft.hunt;

import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.Order;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.stream.IntStream;

/** Where the beast of a contract will be. A far site is only guessed from what the world will be made of: nothing is loaded nor made for it. */
final class Sites {
    private static final int TRIES = 300, PLACES = 64, AROUND = 48;

    private Sites() {}

    /** Promising land for this habitat, a short walk away where there is some, or null. */
    @Nullable
    static BlockPos find(ServerLevel level, BlockPos from, BeastSpawning.Habitat habitat) {
        var source = level.getChunkSource();
        RandomSource random = level.random;
        double nearest = Mth.lerp(random.nextDouble(), Order.NEAREST, Order.NEAREST_AT_MOST);
        for (int i = 0; i < TRIES; i++) {
            double far = Mth.lerp((double) i / TRIES, nearest, Order.FURTHEST), angle = random.nextDouble() * Mth.TWO_PI;
            int x = Mth.floor(from.getX() + Math.cos(angle) * far), z = Mth.floor(from.getZ() + Math.sin(angle) * far);
            // The biome above the ground costs much less than the height of the ground.
            if (!livesAt(level, habitat, x, source.getGenerator().getSeaLevel(), z)) {
                continue;
            }
            int y = surface(level, x, z);
            if (y > source.getGenerator().getSeaLevel() && livesAt(level, habitat, x, y, z)) {
                BlockPos at = new BlockPos(x, y, z);
                if (level.getWorldBorder().isWithinBounds(at) && BeastSpawning.isFarFromHomes(level, at) && BeastSpawning.isAlone(level, at)
                        && Appearing.isFlat(y, IntStream.of(surface(level, x + 8, z), surface(level, x - 8, z), surface(level, x, z + 8), surface(level, x, z - 8))
                        .map(height -> y + (height - y) / 2))) {
                    return at;
                }
            }
        }
        return null;
    }

    private static boolean livesAt(ServerLevel level, BeastSpawning.Habitat habitat, int x, int y, int z) {
        var source = level.getChunkSource();
        return source.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z),
                source.randomState().sampler()).is(habitat.biomes());
    }

    private static int surface(ServerLevel level, int x, int z) {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }

    /** A good place close to the site, now that it is loaded, or null. */
    @Nullable
    static BlockPos ready(ServerLevel level, Hunt.Place site) {
        RandomSource random = level.random;
        for (int i = 0; i < PLACES; i++) {
            // From the middle outwards.
            double far = (double) i / PLACES * AROUND, angle = random.nextDouble() * Mth.TWO_PI;
            BlockPos column = BlockPos.containing(site.x() + Math.cos(angle) * far, 0, site.z() + Math.sin(angle) * far);
            if (level.isPositionEntityTicking(column)) {
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
                if (BeastSpawning.hasRoom(level, at) && BeastSpawning.isAlone(level, at)
                        && !level.hasNearbyAlivePlayer(at.getX(), at.getY(), at.getZ(), Appearing.FROM_PLAYERS)) {
                    return at;
                }
            }
        }
        return null;
    }

    static Hunt.Place place(ServerLevel level, BlockPos at) {
        return new Hunt.Place(level.dimension().location().toString(), at.getX() + 0.5, at.getZ() + 0.5);
    }

    /** Whether a contract waits for its beast there: no other one appears in the way. */
    static boolean isKept(ServerLevel level, BlockPos at) {
        String dimension = level.dimension().location().toString();
        return HuntBook.of(level.getServer()).orders().stream().map(Order::site).anyMatch(site -> site.dimension().equals(dimension)
                && Mth.lengthSquared(site.x() - at.getX(), site.z() - at.getZ()) < Appearing.REGION * Appearing.REGION);
    }
}
