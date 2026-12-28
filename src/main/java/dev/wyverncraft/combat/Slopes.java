package dev.wyverncraft.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Whether the ground goes down in front of a hunter: blocks, stairs or slabs, all count by their height. */
public final class Slopes {
    private static final double START_DROP = 2, START_WITHIN = 5, GO_ON_DROP = 0.5, GO_ON_WITHIN = 2.5;
    private static final double STEP = 0.5, HIGHEST_STEP = 1.01, BUMP = 0.1;

    private Slopes() {}

    public static boolean canStart(Player player) {
        return player.onGround() && drop(player, START_WITHIN) >= START_DROP;
    }

    /** Between two steps the hunter is in the air for a moment. */
    static boolean goesOn(Player player) {
        return drop(player, GO_ON_WITHIN) >= GO_ON_DROP;
    }

    /** How much lower the ground gets within this distance, where the hunter looks. A cliff or a wall ends the slope. */
    private static double drop(Player player, double within) {
        double yaw = player.getYRot() * Mth.DEG_TO_RAD, x = -Math.sin(yaw), z = Math.cos(yaw);
        double top = player.getY(), ground = ground(player, player.getX(), top, player.getZ());
        if (ground == Double.NEGATIVE_INFINITY) {
            return 0;
        }
        for (double ahead = STEP; ahead <= within; ahead += STEP) {
            double next = ground(player, player.getX() + x * ahead, ground, player.getZ() + z * ahead);
            if (next > ground + BUMP || next < ground - HIGHEST_STEP) {
                break;
            }
            ground = next;
        }
        return top - ground;
    }

    /** Height of the floor in this column, from just above {@code from} down. Far below when there is none. */
    private static double ground(Player player, double x, double from, double z) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, from + HIGHEST_STEP, z).mutable();
        for (int i = 0; i < 4; i++, pos.move(0, -1, 0)) {
            double left = x - pos.getX(), front = z - pos.getZ();
            // The highest part of a stair at this very place.
            var height = player.level().getBlockState(pos).getCollisionShape(player.level(), pos).toAabbs().stream()
                    .filter(box -> left >= box.minX && left <= box.maxX && front >= box.minZ && front <= box.maxZ).mapToDouble(box -> box.maxY).max();
            if (height.isPresent()) {
                return pos.getY() + height.getAsDouble();
            }
        }
        return Double.NEGATIVE_INFINITY;
    }
}
