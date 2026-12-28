package dev.wyverncraft.beast;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Walks where it is told, but turns no faster than such a body can: hunters who run around it stay behind it for a while. */
final class BeastSteering extends MoveControl {
    /** Past this angle from its way it hardly moves forward: it turns first. */
    private static final float ASIDE = 35, SLOWEST = 0.12f;
    private static final double SIDESTEP = 0.4;

    BeastSteering(GreatBeast<?, ?> beast) {
        super(beast);
    }

    /** One tick of a slow step to its right, negative to its left. */
    void sidestep(float right) {
        strafe(0, right);
        speedModifier = SIDESTEP;
    }

    @Override
    public void tick() {
        float before = mob.getYRot();
        boolean walks = operation == Operation.MOVE_TO;
        super.tick();
        if (walks) {
            float aside = Math.abs(Mth.wrapDegrees(mob.getYRot() - before));
            mob.setYRot(Mth.approachDegrees(before, mob.getYRot(), ((GreatBeast<?, ?>) mob).turnPerTick()));
            if (aside > ASIDE) {
                mob.setSpeed(mob.getSpeed() * Math.max(SLOWEST, Mth.cos(aside * Mth.DEG_TO_RAD)));
            }
        }
    }
}
