package dev.wyverncraft.beast;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** While it hunts nobody, the smell of meat on the ground draws it, and it eats it. */
final class BloodClawScent extends Goal {
    private static final double SMELLS = 20, SPEED = 0.9;
    private static final int LOOKS_EVERY = 20;

    private final BloodClaw beast;
    @Nullable
    private ItemEntity meat;

    BloodClawScent(BloodClaw beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (beast.getTarget() != null || beast.isReturning() || beast.tickCount % LOOKS_EVERY != 0) {
            return false;
        }
        meat = beast.closestMeat(SMELLS);
        return meat != null;
    }

    @Override
    public boolean canContinueToUse() {
        return meat != null && meat.isAlive() && beast.getTarget() == null && !beast.isReturning();
    }

    @Override
    public void stop() {
        meat = null;
        beast.getNavigation().stop();
    }

    @Override
    public void tick() {
        beast.getLookControl().setLookAt(meat, 9, 40);
        if (beast.isAtMeat(meat)) {
            beast.eat(meat);
            beast.playSound(SoundEvents.GENERIC_EAT, 1.2f, 0.6f);
        } else if (beast.getNavigation().isDone() || beast.tickCount % LOOKS_EVERY == 0) {
            beast.getNavigation().moveTo(meat, SPEED);
        }
    }
}
