package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.GalevoltCharge;
import dev.wyverncraft.beast.rules.GalevoltMind;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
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
    private static final int LONGEST_FLIGHT = 28 * 20, LEAST_ATTACKS = 5, DIVES_AFTER = 2, STUCK_TICKS = 25;
    /** Each broken wing makes it wait this much longer on the ground. */
    private static final double HURT_WING = 0.5;

    // With nobody to fight it spends about 70 % of its time in the sky, around its home. Ticks: at least, and up to as much more
    private static final int RESTS = 15 * 20, RESTS_MORE = 6 * 20, STROLLS = 45 * 20, STROLLS_MORE = 15 * 20;
    private static final double STROLLS_HIGH = 14, STROLL_NEAR = 20, STROLL_FAR = 36, ARRIVES = 6;

    private final Galevolt beast;
    private int pause, closing, grounded, airTicks, attacks, planned = LEAST_ATTACKS, stuck, side = 1;
    /** Ticks on the ground with nobody to fight, how long it stays there this time, and how long it will fly. */
    private int idle, rests = RESTS, strolls = STROLLS;
    @Nullable
    private Vec3 towards;

    GalevoltHunt(Galevolt beast) {
        this.beast = beast;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** In the sky it always decides, if only to land. */
    @Override
    public boolean canUse() {
        LivingEntity target = beast.getTarget();
        return beast.move() != null || beast.isAirborne() || target != null && target.isAlive() || wantsToStroll();
    }

    /** At each tick, whatever it does. */
    void live() {
        idle = beast.getTarget() == null && !beast.isAirborne() && beast.move() == null ? idle + 1 : 0;
    }

    private boolean wantsToStroll() {
        return idle >= rests * (1 + HURT_WING * beast.brokenWings()) && GalevoltConfig.flies() && !beast.isReturning() && beast.onGround() && beast.hasOpenSky();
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
        } else if (wantsToStroll()) {
            towards = null;
            rests = RESTS + beast.getRandom().nextInt(RESTS_MORE);
            strolls = STROLLS + beast.getRandom().nextInt(STROLLS_MORE);
            beast.begin(GalevoltMove.TAKEOFF);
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
            GalevoltMove next = beast.mind().choose(new GalevoltMind.Scene(distance, angle, beast.chargeLevel(), beast.isEnraged(), isFlanked(), canFly(), mayFly()),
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

    private boolean canFly() {
        return GalevoltConfig.flies() && beast.hasOpenSky();
    }

    private boolean mayFly() {
        return grounded >= GalevoltConfig.groundTicks() * (1 + HURT_WING * beast.brokenWings()) && canFly();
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
        if (beast.isSpent()) {
            comeDown(null);
            return;
        }
        stuck = beast.horizontalCollision || beast.verticalCollision ? stuck + 1 : 0;
        if (target == null && !beast.isReturning() && stuck <= STUCK_TICKS && airTicks < strolls) {
            stroll();
            return;
        }
        // It does not land with its great beam ready.
        boolean done = attacks >= planned && beast.chargeLevel() != GalevoltCharge.Level.OVERCHARGED;
        if (target == null || beast.wantsToRoar() || stuck > STUCK_TICKS || done || airTicks > LONGEST_FLIGHT) {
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

    /** From one place to the next, always the same way around its home, well above the ground. */
    private void stroll() {
        if (towards == null || towards.subtract(beast.position()).horizontalDistance() < ARRIVES) {
            var random = beast.getRandom();
            Vec3 home = beast.home().getBottomCenter(), out = beast.position().subtract(home).multiply(1, 0, 1);
            Vec3 way = (out.lengthSqr() < 1 ? new Vec3(1, 0, 0) : out.normalize()).yRot(side * (50 + random.nextInt(40)) * Mth.DEG_TO_RAD);
            Vec3 at = home.add(way.scale(Mth.lerp(random.nextDouble(), STROLL_NEAR, STROLL_FAR)));
            double ground = beast.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z));
            towards = new Vec3(at.x, Math.max(ground, home.y) + STROLLS_HIGH * beast.getScale(), at.z);
        }
        beast.fly(towards, CRUISE);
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
