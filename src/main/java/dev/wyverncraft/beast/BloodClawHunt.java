package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BloodClawMind;
import dev.wyverncraft.beast.rules.BloodClawMove;
import dev.wyverncraft.beast.rules.BloodClawTemper.Mood;
import dev.wyverncraft.harm.Bleeding;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * Harasses its target: it turns around it, comes in for a few attacks in a row, and leaves again. It also runs to its only feast, and home when
 * it is about to die. Distances are those of an ordinary one.
 */
final class BloodClawHunt extends Goal {
    /** What it asks for: on the ground, it goes as fast as the square of it. About 5, 8 and 10 blocks a second. */
    private static final double PROWL = 1.16, RUN = 1.47, CHASE = 1.64;
    /** How much of its real speed is left. */
    private static final double LIMPS = 0.35, TIRED = 0.5, HURT_PAW = 0.8;
    /** Distance at which it turns around its target, how far each step goes, and how long it does. */
    private static final double CIRCLE = 6.5;
    private static final float CIRCLE_STEP = 50;
    private static final int LEAST_CIRCLING = 20, MORE_CIRCLING = 20;
    /** What it wanted to do has become impossible after this many ticks. */
    private static final int PATIENCE = 50;
    private static final int ZIGZAG_TICKS = 30, ZIGZAG_TURN = 8;
    private static final double MOST_CLIMB = 4;
    private static final double SMELLS_FEAST = 24;
    private static final int FEAST_PATIENCE = 200;
    private static final double PREFERS_WITHIN = 16;
    /** On its way home it only bites those who are this close. */
    private static final double DEFENDS = 5;

    private final BloodClaw beast;
    private int circling, zigzag, side = 1, patience;
    @Nullable
    private BloodClawMove planned;
    @Nullable
    private BloodClaw.Wall wall;
    /** It looks for its feast while this lasts. */
    private int starving;
    @Nullable
    private ItemEntity meat;

    BloodClawHunt(BloodClaw beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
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
        forget();
        beast.getNavigation().stop();
    }

    void forget() {
        planned = null;
        wall = null;
        meat = null;
        circling = zigzag = starving = 0;
    }

    /** Runs to a piece of meat to devour it. */
    void starve() {
        forget();
        starving = FEAST_PATIENCE;
    }

    /** It turns around its target before it comes back. */
    void leave() {
        planned = null;
        int ticks = LEAST_CIRCLING + beast.getRandom().nextInt(MORE_CIRCLING + 1);
        LivingEntity target = beast.getTarget();
        // The smell of blood does not let it wait.
        boolean blood = target != null && Bleeding.isBleeding(target);
        circling = beast.mood() == Mood.TIRED ? ticks * 2 : beast.mood() == Mood.FURY || blood ? ticks / 2 : ticks;
        side = beast.getRandom().nextBoolean() ? 1 : -1;
    }

    @Override
    public void tick() {
        prefer();
        LivingEntity target = beast.getTarget();
        if (beast.move() != null || target == null) {
            return;
        }
        beast.getLookControl().setLookAt(target, 12, 40);
        if (starving > 0) {
            findFood(target);
            return;
        }
        if (beast.wantsToRoar()) {
            beast.getNavigation().stop();
            beast.begin(BloodClawMove.ROAR);
            return;
        }
        double distance = beast.distanceOnGround(target.position());
        if (beast.isLimping() && distance > DEFENDS && beast.distanceOnGround(beast.home().getBottomCenter()) > DEFENDS) {
            if (beast.getNavigation().isDone()) {
                Vec3 step = DefaultRandomPos.getPosTowards(beast, 16, 7, beast.home().getBottomCenter(), Math.PI / 2);
                if (step != null) {
                    go(step, RUN);
                }
            }
            return;
        }
        if (circling > 0) {
            circling--;
            circle(target, distance);
        } else if (zigzag > 0) {
            zigzag--;
            zigzag(target);
        } else {
            attack(target, distance);
        }
    }

    private double speed(double wanted) {
        double speed = beast.isLimping() ? LIMPS : beast.mood() == Mood.FURY ? BloodClawMove.FURY_SPEED : beast.mood() == Mood.TIRED ? TIRED : 1;
        return wanted * Math.sqrt(speed * (beast.brokenForelegs() > 0 ? HURT_PAW : 1));
    }

    private void go(Vec3 at, double speed) {
        beast.getNavigation().moveTo(at.x, at.y, at.z, speed(speed));
    }

    /** Somebody who bleeds, when it has the choice. */
    private void prefer() {
        if (beast.tickCount % 20 != 0 || beast.getTarget() == null || Bleeding.isBleeding(beast.getTarget())) {
            return;
        }
        beast.level().players().stream().filter(player -> Bleeding.isBleeding(player) && player.distanceToSqr(beast) < PREFERS_WITHIN * PREFERS_WITHIN
                && beast.canAttack(player) && beast.hasLineOfSight(player)).min(Comparator.comparingDouble(beast::distanceToSqr)).ifPresent(beast::setTarget);
    }

    private void circle(LivingEntity target, double distance) {
        if (distance > BloodClawMind.FAR) {
            circling = 0;
            return;
        }
        if (beast.tickCount % 6 == 0 || beast.getNavigation().isDone()) {
            Vec3 out = beast.position().subtract(target.position()).multiply(1, 0, 1);
            if (out.lengthSqr() < 1e-3) {
                out = new Vec3(1, 0, 0);
            }
            go(target.position().add(out.normalize().yRot(side * CIRCLE_STEP * Mth.DEG_TO_RAD).scale(CIRCLE * beast.getScale())), PROWL);
        }
    }

    private void zigzag(LivingEntity target) {
        if (zigzag % ZIGZAG_TURN == 0) {
            side = -side;
            Vec3 way = target.position().subtract(beast.position()).multiply(1, 0, 1).normalize();
            go(beast.position().add(way.yRot(side * 45 * Mth.DEG_TO_RAD).scale(5)), RUN);
        }
    }

    private void attack(LivingEntity target, double distance) {
        if (distance > BloodClawMind.FAR) {
            planned = null;
            follow(target, CHASE);
            return;
        }
        if (planned == null) {
            wall = distance > BloodClawMind.CONTACT && beast.mood() != Mood.TIRED ? beast.findWall(target) : null;
            planned = beast.mind().choose(new BloodClawMind.Scene(distance, wall != null, isFlanked(), beast.mood() == Mood.FURY, beast.mood() == Mood.TIRED,
                    beast.isFed()), beast.getRandom().nextDouble());
            patience = PATIENCE;
            if (planned == null) {
                if (distance > BloodClawMind.MIDDLE) {
                    zigzag = ZIGZAG_TICKS;
                } else {
                    follow(target, RUN);
                }
                return;
            }
        }
        if (patience-- <= 0) {
            planned = null;
            follow(target, RUN);
            return;
        }
        if (planned == BloodClawMove.RICOCHET) {
            if (beast.distanceOnGround(wall.at()) <= BloodClaw.JUMPS_TO_WALL) {
                beast.cling(wall);
                planned = null;
            } else {
                go(wall.at(), CHASE);
            }
            return;
        }
        boolean suits = planned.suits(distance, beast.angleTo(target)), sees = beast.getSensing().hasLineOfSight(target);
        if (suits && sees && beast.onGround() && Math.abs(target.getY() - beast.getY()) < MOST_CLIMB) {
            BloodClawMove next = planned;
            planned = null;
            beast.beginAll(next);
        } else if (distance > planned.furthest() || !sees) {
            follow(target, RUN);
        } else {
            beast.getNavigation().stop();
            beast.face(target);
        }
    }

    private void follow(LivingEntity target, double speed) {
        if (beast.tickCount % 5 == 0 || beast.getNavigation().isDone()) {
            beast.getNavigation().moveTo(target, speed(speed));
        }
    }

    /** At least two hunters beside or behind it. */
    private boolean isFlanked() {
        return beast.level().players().stream().filter(player -> isBeside(player)).limit(2).count() == 2;
    }

    private boolean isBeside(Player player) {
        return player.isAlive() && beast.canAttack(player) && beast.distanceOnGround(player.position()) < 6 && Math.abs(beast.angleTo(player)) > 60;
    }

    /** Without any meat around, it runs away with a piece that it had kept. */
    private void findFood(LivingEntity target) {
        starving--;
        if (meat == null || !meat.isAlive()) {
            meat = beast.closestMeat(SMELLS_FEAST);
            if (meat == null) {
                Vec3 away = DefaultRandomPos.getPosAway(beast, 14, 6, target.position());
                meat = beast.leaveMeat(away == null ? beast.position() : away);
            }
        }
        if (beast.isAtMeat(meat)) {
            starving = 0;
            beast.feastOn(meat);
        } else if (beast.getNavigation().isDone() || beast.tickCount % 10 == 0) {
            go(meat.position(), CHASE);
        }
    }
}
