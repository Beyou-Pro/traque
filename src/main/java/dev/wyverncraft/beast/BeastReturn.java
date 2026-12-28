package dev.wyverncraft.beast;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Goes back to the middle of its territory, step by step: the way is longer than what it can plan. */
final class BeastReturn extends Goal {
    private static final double SPEED = 1.3;

    private final GreatBeast<?, ?> beast;

    BeastReturn(GreatBeast<?, ?> beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return beast.isReturning() && beast.move() == null;
    }

    @Override
    public void stop() {
        beast.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (beast.getNavigation().isDone()) {
            Vec3 step = DefaultRandomPos.getPosTowards(beast, 16, 7, beast.home().getBottomCenter(), Math.PI / 2);
            if (step != null) {
                beast.getNavigation().moveTo(step.x, step.y, step.z, SPEED);
            }
        }
    }
}
