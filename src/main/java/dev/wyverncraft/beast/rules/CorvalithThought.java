package dev.wyverncraft.beast.rules;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * What the Corvalith does between two attacks. Its body no longer follows the hunter meanwhile: this is when its flanks and its
 * tail are open. The order is the one sent to clients: add at the end.
 */
public enum CorvalithThought {
    /** Stands still and follows the hunter with its head. */
    WATCH(20, 40),
    /** Turns its head one way, then the other. */
    LOOK_AROUND(26, 44),
    /** Puts its beak in the plumes of its left flank. */
    PREEN(34, 50),
    /** A few slow steps, without turning. */
    SIDESTEP_LEFT(20, 32), SIDESTEP_RIGHT(20, 32),
    /** After a great effort: low, its beak open. */
    CATCH_BREATH(30, 50);

    /** Two pauses of this length never follow each other. */
    public static final int LONG_FROM = 36;
    /** Of going straight on to the next attack after a light one. */
    public static final double CHAIN_CHANCE = 0.25;
    /** Then it only takes this long. */
    public static final int CHAIN_TICKS = 12;
    public static final double LIMPING = 1.3;

    private static final List<CorvalithThought> LIGHT = Arrays.stream(values()).filter(thought -> thought != CATCH_BREATH).toList();

    private final int shortest, longest;

    CorvalithThought(int shortest, int longest) {
        this.shortest = shortest;
        this.longest = longest;
    }

    public record Pause(CorvalithThought thought, int ticks) {}

    /** Whether its head follows the hunter. */
    public boolean isWatching() {
        return this == WATCH || isStepping();
    }

    public boolean isStepping() {
        return this == SIDESTEP_LEFT || this == SIDESTEP_RIGHT;
    }

    /**
     * What comes after an attack, or null when it chains with the next one. It never chains twice in a row, nor when it limps.
     *
     * @param after   the attack that has just ended
     * @param before  ticks of the pause before that attack, 0 when it was chained
     * @param random  from 0 to 1 excluded
     */
    @Nullable
    public static Pause next(CorvalithMove after, boolean limping, int before, DoubleSupplier random) {
        if (after.isFall()) {
            // It has been on the ground long enough.
            return new Pause(WATCH, WATCH.shortest);
        }
        if (!after.isGreat() && !limping && before > 0 && random.getAsDouble() < CHAIN_CHANCE) {
            return null;
        }
        CorvalithThought thought = after.isGreat() ? CATCH_BREATH : LIGHT.get((int) (random.getAsDouble() * LIGHT.size()));
        double ticks = (thought.shortest + (thought.longest - thought.shortest) * random.getAsDouble()) * (limping ? LIMPING : 1);
        return new Pause(thought, (int) Math.round(before >= LONG_FROM ? Math.min(ticks, LONG_FROM - 1) : ticks));
    }
}
