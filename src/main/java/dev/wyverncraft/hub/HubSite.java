package dev.wyverncraft.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Grounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/** Dry and nearly flat land for the hub, close to where the world would begin. Only guessed from what the world will be made of: nothing is loaded. */
final class HubSite {
    private static final TagKey<Biome> TOO_WILD = TagKey.create(Registries.BIOME, Wyverncraft.id("too_wild_for_a_hub"));
    /** In chunks: no village nor outpost under the hub, nor right beside it. */
    private static final int FROM_OTHERS = 7;
    /** Along each side, for the first look and for the second one. */
    private static final int FEW = 2, MANY = 6;

    private HubSite() {}

    @Nullable
    static BlockPos find(ServerLevel level) {
        BlockPos from = level.getChunkSource().randomState().sampler().findSpawnPosition();
        BlockPos best = null;
        int leastUneven = Integer.MAX_VALUE;
        for (int i = 0; i < Grounds.TRIES; i++) {
            int[] step = Grounds.spiral(i);
            int x = from.getX() + step[0] * Grounds.STEP, z = from.getZ() + step[1] * Grounds.STEP;
            if (isTooWild(level, x, z)) {
                continue;
            }
            // Most places fail the first look, which costs little.
            int[] heights = heights(level, x, z, FEW);
            if (heights == null || spread(heights) >= leastUneven) {
                continue;
            }
            heights = heights(level, x, z, MANY);
            if (heights != null && spread(heights) < leastUneven && !isTaken(level, x, z)) {
                leastUneven = spread(heights);
                best = new BlockPos(x, Grounds.middle(heights) - 1, z);
            }
            if (Grounds.isEven(leastUneven, i)) {
                break;
            }
        }
        return best;
    }

    /** The same place at the height of the real ground, once it is loaded: caves and rivers are not guessed. */
    static BlockPos settle(ServerLevel level, BlockPos middle) {
        int half = Grounds.SIZE / 2;
        int[] heights = IntStream.rangeClosed(0, MANY).flatMap(i -> IntStream.rangeClosed(0, MANY).map(j -> HubBuilder.ground(level,
                middle.getX() - half + i * Grounds.SIZE / MANY, middle.getZ() - half + j * Grounds.SIZE / MANY))).toArray();
        return middle.atY(Math.max(Grounds.middle(heights), level.getChunkSource().getGenerator().getSeaLevel()));
    }

    /** Null as soon as one is not above the sea. */
    @Nullable
    private static int[] heights(ServerLevel level, int x, int z, int parts) {
        var source = level.getChunkSource();
        int reach = Grounds.SIZE / 2 + 4;
        int[] heights = new int[(parts + 1) * (parts + 1)];
        for (int i = 0; i < heights.length; i++) {
            int dx = -reach + i % (parts + 1) * 2 * reach / parts, dz = -reach + i / (parts + 1) * 2 * reach / parts;
            heights[i] = source.getGenerator().getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState());
            if (heights[i] <= source.getGenerator().getSeaLevel()) {
                return null;
            }
        }
        return heights;
    }

    /** Where trees hide everything, or where the land is water. */
    private static boolean isTooWild(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        int half = Grounds.SIZE / 2, y = QuartPos.fromBlock(source.getGenerator().getSeaLevel() + 8);
        for (int[] at : new int[][] {{x, z}, {x - half, z - half}, {x + half, z - half}, {x - half, z + half}, {x + half, z + half}}) {
            if (source.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at[0]), y, QuartPos.fromBlock(at[1]),
                    source.randomState().sampler()).is(TOO_WILD)) {
                return true;
            }
        }
        return false;
    }

    private static int spread(int[] heights) {
        return IntStream.of(heights).max().orElseThrow() - IntStream.of(heights).min().orElseThrow();
    }

    private static boolean isTaken(ServerLevel level, int x, int z) {
        var sets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        return List.of(BuiltinStructureSets.VILLAGES, BuiltinStructureSets.PILLAGER_OUTPOSTS).stream().anyMatch(set ->
                sets.get(set).isPresent() && level.getChunkSource().getGeneratorState().hasStructureChunkInRange(sets.getOrThrow(set), x >> 4, z >> 4, FROM_OTHERS));
    }
}
