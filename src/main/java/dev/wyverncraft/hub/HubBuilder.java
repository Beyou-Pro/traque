package dev.wyverncraft.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.rules.Grounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Puts the hub in the world. {@code tools/hub/make_hub.py} makes the structure; this levels the land under it and joins it to the land around. */
final class HubBuilder {
    /** The neighbours are not told: nothing falls, flows nor breaks while it is being built. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Beyond the slope, what is left of the trees that were cut goes too. */
    private static final int TREES = 9, LEAF_FROM_LOG = 4;

    private HubBuilder() {}

    /** @return where people arrive, or null when the structure is missing */
    @Nullable
    static BlockPos build(ServerLevel level, BlockPos middle) {
        var template = level.getStructureManager().get(Wyverncraft.id("hub")).orElse(null);
        if (template == null) {
            Wyverncraft.LOGGER.error("The structure of the hub is missing");
            return null;
        }
        BlockPos corner = middle.offset(-Grounds.SIZE / 2, 0, -Grounds.SIZE / 2);
        // Those of a hub that was here before. Whoever another mod added is not in the structure, so nobody would put them back.
        level.getEntitiesOfClass(Townsfolk.class, new AABB(corner).expandTowards(Grounds.SIZE, Grounds.HEIGHT, Grounds.SIZE),
                one -> one.role().getNamespace().equals(Wyverncraft.ID)).forEach(Townsfolk::discard);
        List<BlockPos> stumps = new ArrayList<>();
        BlockState usual = usualSurface(level, middle);
        for (int x = -Grounds.SLOPE; x < Grounds.SIZE + Grounds.SLOPE; x++) {
            for (int z = -Grounds.SLOPE; z < Grounds.SIZE + Grounds.SLOPE; z++) {
                double outside = Grounds.outside(x, z);
                if (outside <= Grounds.SLOPE) {
                    level(level, corner.offset(x, 0, z), outside, usual, stumps);
                }
            }
        }
        clearTrees(level, corner, stumps);
        BlockPos base = corner.below(Grounds.GROUND);
        template.placeInWorld(level, base, base, new StructurePlaceSettings().setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING),
                level.random, QUIETLY);
        return corner.offset(Grounds.ARRIVAL_X, 1, Grounds.ARRIVAL_Z);
    }

    /** The highest block of the land itself, or the surface of the water. Neither trees nor plants. */
    static int ground(ServerLevel level, int x, int z) {
        var at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (at.getY() > level.getMinBuildHeight() && !isLand(level.getBlockState(at))) {
            at.move(0, -1, 0);
        }
        return at.getY();
    }

    private static boolean isLand(BlockState state) {
        return !state.getFluidState().isEmpty() || state.blocksMotion() && !isTree(state) && !state.is(BlockTags.REPLACEABLE) && !state.is(Blocks.BAMBOO)
                && !state.is(Blocks.CACTUS) && !state.is(Blocks.PUMPKIN) && !state.is(Blocks.MELON);
    }

    private static boolean isTree(BlockState state) {
        return isTrunk(state) || state.is(BlockTags.LEAVES) || state.is(Blocks.BEE_NEST) || state.is(Blocks.MANGROVE_ROOTS);
    }

    /** What goes entirely once a part of it is cut. */
    private static boolean isTrunk(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK);
    }

    /** What to put where the surface is water. */
    private static BlockState usualSurface(ServerLevel level, BlockPos middle) {
        for (int i = 0; i < Grounds.SIZE; i++) {
            BlockState state = level.getBlockState(new BlockPos(middle.getX() + i, ground(level, middle.getX() + i, middle.getZ()), middle.getZ()));
            if (state.getFluidState().isEmpty()) {
                return bare(state);
            }
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** The snow that lay on it is gone. */
    private static BlockState bare(BlockState state) {
        return state.hasProperty(SnowyDirtBlock.SNOWY) ? state.setValue(SnowyDirtBlock.SNOWY, false) : state;
    }

    /** One column, from its sky to its rock. */
    private static void level(ServerLevel level, BlockPos hub, double outside, BlockState usual, List<BlockPos> stumps) {
        int natural = ground(level, hub.getX(), hub.getZ()), height = Grounds.height(hub.getY(), natural, outside);
        var at = hub.mutable().setY(natural);
        BlockState surface = level.getBlockState(at);
        if (!surface.getFluidState().isEmpty()) {
            // The water around is neither drained nor cut open.
            if (outside > 0 && height <= natural) {
                height = natural;
            } else {
                surface = usual;
            }
        }
        if (surface.is(Blocks.DIRT)) {
            // A tree stood there.
            surface = usual;
            set(level, at, usual);
        }
        boolean changed = height != natural || outside == 0;
        int top = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE, hub.getX(), hub.getZ()), outside == 0 ? hub.getY() + Grounds.HEIGHT : 0);
        // Grass, flowers and snow stay where the land does not move.
        for (int y = top; y > height; y--) {
            BlockState there = level.getBlockState(at.setY(y));
            if (!there.isAir() && (changed || isTree(there) || y > natural + 1)) {
                if (isTrunk(there)) {
                    stumps.add(at.immutable());
                }
                set(level, at, Blocks.AIR.defaultBlockState());
            }
        }
        if (!changed) {
            return;
        }
        surface = bare(surface);
        BlockState under = surface.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : surface;
        set(level, at.setY(height), surface);
        // Under the hub, everything is full: its pond and its foundations need it.
        int full = outside == 0 ? Grounds.GROUND + 1 : 2;
        for (int y = height - 1; y > level.getMinBuildHeight() && (y >= height - full || !isFull(level, at.setY(y))); y--) {
            if (y > natural - 1 || !isFull(level, at.setY(y))) {
                set(level, at.setY(y), under);
            }
        }
    }

    private static boolean isFull(ServerLevel level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return !isTree(state) && state.isCollisionShapeFullBlock(level, at);
    }

    /** What is left, further away, of the trees that were cut. */
    private static void clearTrees(ServerLevel level, BlockPos corner, List<BlockPos> stumps) {
        var cut = new ArrayDeque<>(stumps);
        while (!cut.isEmpty()) {
            BlockPos.withinManhattan(cut.poll(), 1, 1, 1).forEach(near -> {
                double outside = Grounds.outside(near.getX() - corner.getX(), near.getZ() - corner.getZ());
                if (outside <= Grounds.SLOPE + TREES && isTrunk(level.getBlockState(near))) {
                    set(level, near, Blocks.AIR.defaultBlockState());
                    cut.add(near.immutable());
                }
            });
        }
        int reach = Grounds.SLOPE + TREES + LEAF_FROM_LOG;
        var at = new BlockPos.MutableBlockPos();
        for (int x = -reach; x < Grounds.SIZE + reach; x++) {
            for (int z = -reach; z < Grounds.SIZE + reach; z++) {
                double outside = Grounds.outside(x, z);
                if (outside > Grounds.SLOPE && outside <= reach) {
                    at.set(corner.getX() + x, 0, corner.getZ() + z);
                    int ground = ground(level, at.getX(), at.getZ());
                    for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()); y > ground; y--) {
                        if (level.getBlockState(at.setY(y)).is(BlockTags.LEAVES) && !hasLog(level, at)) {
                            set(level, at, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private static boolean hasLog(ServerLevel level, BlockPos leaf) {
        for (BlockPos near : BlockPos.withinManhattan(leaf, LEAF_FROM_LOG, LEAF_FROM_LOG, LEAF_FROM_LOG)) {
            if (level.getBlockState(near).is(BlockTags.LOGS)) {
                return true;
            }
        }
        return false;
    }

    private static void set(ServerLevel level, BlockPos at, BlockState state) {
        Clearable.tryClear(level.getBlockEntity(at));
        level.setBlock(at, state, QUIETLY);
    }
}
