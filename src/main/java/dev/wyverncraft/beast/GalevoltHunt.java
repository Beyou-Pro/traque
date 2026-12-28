package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.GalevoltMind;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Holds its ground like a great predator, then takes off for a few attacks and comes down again. Distances are those of an ordinary one. */
final class GalevoltHunt extends Goal {
    /** What it asks for: on the ground, it goes as fast as the square of it. */
    private static final double WALK = 1.1, RUN = 1.45;
    /** Once it has chosen to come closer, it does for this long. */
    private static final int CLOSING_TICKS = 70;
    private static final double MOST_CLIMB = 4;
    /** Behind this angle it turns before the end of its pause. */
    private static final float ASIDE = 50;

    // In the sky: around its target, at this height, so far ahead at each moment
    static final double HIGH = 9;
    private static final double ORBIT = 11, CRUISE = 0.55, LANDS_FROM = 13;
    private static final float ORBIT_STEP = 45;
    private static final int LONGEST_FLIGHT = 22 * 20, LEAST_ATTACKS = 4, DIVES_AFTER = 2, STUCK_TICKS = 25;
    /** Each broken wing makes it wait this much longer on the ground. */
    private static final double HURT_WING = 0.5;

    private final Galevolt beast;
    private int pause, closing, grounded, airTicks, attacks, planned = LEAST_ATTACKS, stuck, side = 1;

    GalevoltHunt(Galevolt beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** In the sky it always decides, if only to land. */
    @Override
    public boolean canUse() {
        LivingEntity target = beast.getTarget();
        return beast.move() != null || beast.isAirborne() || target != null && target.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        pause = closing = 0;
        beast.getNavigation().stop();
    }

    void forget() {
        pause = closing = grounded = 0;
    }

    /** It has just finished something. */
    void rested() {
        closing = 0;
        var random = beast.getRandom();
        pause = (int) Math.round(beast.mind().pause(beast.isAirborne(), beast.chargeLevel(), beast.isEnraged(), random.nextDouble(), random.nextDouble())
                * GalevoltConfig.pauses());
        side = random.nextBoolean() ? 1 : -1;
    }

    @Override
    public void tick() {
        LivingEntity target = beast.getTarget();
        if (beast.isAirborne()) {
            airTicks++;
            grounded = 0;
        } else {
            airTicks = attacks = 0;
            planned = LEAST_ATTACKS + beast.getRandom().nextInt(2);
            grounded++;
        }
        if (beast.move() != null) {
            return;
        }
        if (target != null) {
            beast.getLookControl().setLookAt(target, 9, 40);
        }
        if (beast.isAirborne()) {
            fly(target);
        } else if (target != null) {
            hunt(target);
        }
    }

    // On the ground

    private void hunt(LivingEntity target) {
        if (beast.wantsToRoar()) {
            beast.getNavigation().stop();
            beast.begin(GalevoltMove.ROAR);
            return;
        }
        double distance = beast.distanceOnGround(target.position());
        float angle = beast.angleTo(target);
        boolean sees = beast.getSensing().hasLineOfSight(target);
        if (pause > 0) {
            pause--;
            if (distance > GalevoltMind.MIDDLE) {
                follow(target, WALK);
            } else if (pause < 12 && Math.abs(angle) > ASIDE) {
                beast.getNavigation().stop();
                beast.face(target);
            } else {
                beast.getNavigation().stop();
            }
            return;
        }
        closing = Math.max(0, closing - 1);
        boolean ready = beast.onGround() && sees && Math.abs(target.getY() - beast.getY()) < MOST_CLIMB * beast.getScale();
        if (ready && (closing == 0 || distance <= GalevoltMind.CONTACT)) {
            GalevoltMove next = beast.mind().choose(new GalevoltMind.Scene(distance, angle, beast.chargeLevel(), beast.isEnraged(), isFlanked(), mayFly()),
                    beast.getRandom().nextDouble());
            if (next != null) {
                closing = 0;
                beast.begin(next);
                return;
            }
            closing = CLOSING_TICKS;
        }
        if (distance > GalevoltMind.CONTACT - 1 || !sees) {
            follow(target, RUN);
        } else {
            beast.getNavigation().stop();
            beast.face(target);
        }
    }

    private boolean mayFly() {
        return GalevoltConfig.flies() && grounded >= GalevoltConfig.groundTicks() * (1 + HURT_WING * beast.brokenWings()) && beast.hasOpenSky();
    }

    private void follow(LivingEntity target, double speed) {
        if (beast.tickCount % 5 == 0 || beast.getNavigation().isDone()) {
            beast.getNavigation().moveTo(target, speed * Math.sqrt(GalevoltConfig.speed()));
        }
    }

    /** Somebody close is beside or behind it, whoever its target is. */
    private boolean isFlanked() {
        return beast.level().players().stream().anyMatch(this::isBeside);
    }

    private boolean isBeside(Player player) {
        return player.isAlive() && beast.canAttack(player) && beast.distanceOnGround(player.position()) < GalevoltMind.CONTACT
                && Math.abs(beast.angleTo(player)) > 90;
    }

    // In the sky

    private void fly(@Nullable LivingEntity target) {
        stuck = beast.horizontalCollision || beast.verticalCollision ? stuck + 1 : 0;
        if (target == null || beast.wantsToRoar() || stuck > STUCK_TICKS || attacks >= planned || airTicks > LONGEST_FLIGHT) {
            comeDown(target);
            return;
        }
        Vec3 out = beast.position().subtract(target.position()).multiply(1, 0, 1);
        if (out.lengthSqr() < 1e-3) {
            out = new Vec3(1, 0, 0);
        }
        double scale = beast.getScale();
        Vec3 next = target.position().add(out.normalize().yRot(side * ORBIT_STEP * Mth.DEG_TO_RAD).scale(ORBIT * scale)).add(0, HIGH * scale, 0);
        beast.fly(next, CRUISE);
        if (pause > 0) {
            pause--;
            return;
        }
        double distance = beast.distanceOnGround(target.position());
        if (beast.hasLineOfSight(target)) {
            GalevoltMove attack = beast.mind().chooseInTheAir(distance, beast.chargeLevel(), attacks >= DIVES_AFTER, beast.getRandom().nextDouble());
            if (attack != null) {
                attacks++;
                beast.begin(attack);
            }
        }
    }

    /** Only over solid ground. Over water it goes home first. */
    private void comeDown(@Nullable LivingEntity target) {
        double altitude = beast.altitude();
        if (Double.isNaN(altitude)) {
            Vec3 home = beast.home().getBottomCenter();
            beast.fly(new Vec3(home.x, Math.max(beast.getY(), home.y + HIGH), home.z), CRUISE);
        } else if (altitude > LANDS_FROM * beast.getScale()) {
            beast.fly(beast.position().add(0, -6, 0), CRUISE);
        } else {
            boolean dives = target != null && !beast.wantsToRoar() && stuck == 0 && beast.hasLineOfSight(target);
            beast.begin(dives ? beast.mind().comesDown(beast.distanceOnGround(target.position()), beast.getRandom().nextDouble()) : GalevoltMove.LANDING);
        }
    }
}
