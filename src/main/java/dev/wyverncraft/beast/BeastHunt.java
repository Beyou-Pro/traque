package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BeastThought;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Thinks, turns towards its target, comes closer, attacks, and runs away once when it goes badly. Distances are those of an ordinary one.
 */
final class BeastHunt<M extends BeastAction, T extends BeastThought> extends Goal {
    private static final int FLEE_TICKS = 120;
    private static final double WALK = 1, RUN = 1.5, FLEE = 1.7, LIMP = 0.75;
    /** This much further than where it runs from, it stops thinking sooner. */
    private static final double TOO_FAR = 2;
    private static final int LEAST_THOUGHT = 20;
    /** Of turning towards somebody behind it instead of sweeping at once, and how long it tries. */
    private static final double TURNS_FIRST = 0.5;
    private static final int PATIENCE = 40;
    private static final double MOST_CLIMB = 4;

    private final GreatBeast<M, T> beast;
    private boolean turnsFirst;
    private int aiming, fleeTicks;

    BeastHunt(GreatBeast<M, T> beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    boolean isFleeing() {
        return fleeTicks > 0;
    }

    void stopFleeing() {
        fleeTicks = 0;
    }

    @Override
    public boolean canUse() {
        LivingEntity target = beast.getTarget();
        return beast.move() != null || target != null && target.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        fleeTicks = 0;
        beast.think(null, 0);
        beast.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = beast.getTarget();
        if (beast.move() != null || target == null) {
            aiming = 0;
            return;
        }
        if (!beast.hasFled() && beast.getHealth() < beast.getMaxHealth() * beast.species().fleesBelow()) {
            beast.setFled();
            fleeTicks = FLEE_TICKS;
            beast.think(null, 0);
            beast.getNavigation().stop();
            beast.flees();
        }
        if (fleeTicks > 0) {
            fleeTicks--;
            flee(target);
            return;
        }
        double distance = Math.sqrt(beast.distanceToSqr(target.getX(), beast.getY(), target.getZ())) / beast.getScale();
        T thought = beast.thought();
        if (thought != null) {
            think(thought, target, distance);
        } else {
            aim(target, distance);
        }
    }

    /** Whatever it does, its body stays turned the same way. */
    private void think(T thought, LivingEntity target, double distance) {
        beast.getNavigation().stop();
        if (thought.isWatching()) {
            beast.watch(target);
        }
        if (thought.sidestep() != 0) {
            ((BeastSteering) beast.getMoveControl()).sidestep(thought.sidestep());
        }
        if (distance > beast.species().runsFrom() + TOO_FAR && beast.stateTicks() >= LEAST_THOUGHT) {
            beast.think(null, 0);
        }
        aiming = 0;
        turnsFirst = beast.getRandom().nextDouble() < TURNS_FIRST;
    }

    private void aim(LivingEntity target, double distance) {
        aiming++;
        beast.watch(target);
        if (distance > beast.species().stopsAt()) {
            if (beast.tickCount % 5 == 0 || beast.getNavigation().isDone()) {
                beast.getNavigation().moveTo(target, (distance > beast.species().runsFrom() ? RUN : WALK) * (beast.isLimping() ? LIMP : 1));
            }
        } else {
            beast.getNavigation().stop();
            beast.face(target);
        }
        if (beast.stateTicks() >= beast.restTicks() && beast.onGround() && Math.abs(target.getY() - beast.getY()) < MOST_CLIMB
                && beast.getSensing().hasLineOfSight(target)) {
            M next = beast.choose(distance, beast.angleTo(target), turnsFirst && aiming < PATIENCE);
            if (next != null) {
                beast.begin(next);
            }
        }
    }

    private void flee(LivingEntity target) {
        if (beast.getNavigation().isDone()) {
            Vec3 away = DefaultRandomPos.getPosAway(beast, 16, 7, target.position());
            if (away != null) {
                beast.getNavigation().moveTo(away.x, away.y, away.z, FLEE * (beast.isLimping() ? LIMP : 1));
            }
        }
    }
}
