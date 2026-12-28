package dev.wyverncraft.hub.social;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a person can stand, and whether they could walk there: a stool or a barrel must not be a way through a wall. */
final class Footing {
    /** How far a hunter can be from what they use. */
    static final double REACH = 2.5;
    /** Over a stool but under the top of a table, and at the height of the eyes. */
    private static final double KNEES = 0.7, EYES = 1.5;

    private Footing() {}

    /** The feet of somebody who stands in the middle of this block, or null. */
    @Nullable
    static Vec3 on(Level level, BlockPos at) {
        return DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, at, true);
    }

    /** @param target a block that may be in the way, being where one goes */
    static boolean leads(Entity walker, Vec3 from, Vec3 to, @Nullable BlockPos target) {
        return isClear(walker, from, to, KNEES, target) && isClear(walker, from, to, EYES, target);
    }

    private static boolean isClear(Entity walker, Vec3 from, Vec3 to, double height, @Nullable BlockPos target) {
        var hit = walker.level().clip(new ClipContext(from.add(0, height, 0), to.add(0, height, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, walker));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    /** Whether one can walk around this block, from the side given to the opposite one. */
    static boolean goesAround(Level level, BlockPos block, Direction side) {
        return isOpen(level, block, side, side.getClockWise()) || isOpen(level, block, side, side.getCounterClockWise());
    }

    private static boolean isOpen(Level level, BlockPos block, Direction side, Direction by) {
        BlockPos beside = block.relative(by);
        return on(level, beside.relative(side)) != null && on(level, beside) != null && on(level, beside.relative(side.getOpposite())) != null;
    }
}
