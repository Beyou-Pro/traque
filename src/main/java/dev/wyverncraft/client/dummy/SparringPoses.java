package dev.wyverncraft.client.dummy;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.SparringMove;
import net.minecraft.util.Mth;

/**
 * The poses of the sparring dummy, in degrees. The attacks follow the ticks of {@link BeastMove}: the weights are where
 * the zone is while it hurts.
 */
final class SparringPoses {
    /**
     * Turn to the left, lean forward, tilt to the left, nod down, look to the left. Then for each arm: backwards (0 hangs
     * down, 180 points up), outwards, and the elbow (negative folds it forward).
     */
    static final int TURN = 0, LEAN = 1, TILT = 2, NOD = 3, LOOK = 4, RIGHT = 5, LEFT = 8, SIZE = 11;

    private enum Ease {
        SMOOTH, FALL, SETTLE;

        float apply(float t) {
            return switch (this) {
                case SMOOTH -> t * t * (3 - 2 * t);
                case FALL -> t * t;
                case SETTLE -> 1 - (1 - t) * (1 - t) * (1 - t);
            };
        }
    }

    /** Pose reached at this tick, and the way it is reached. */
    private record Key(float tick, Ease ease, float[] pose) {}

    private static final float[] ASLEEP = {0, 14, 0, 34, 0, -24, 8, -56, -24, 8, -60};
    private static final float[] READY = {0, 4, 0, 0, 0, -10, 10, -70, 0, 10, -85};

    /** The body faces this much further than the arm that hits, which trails behind. */
    private static final float SPIN_LEAD = 20;

    private static final Key[] SLAM = {
            new Key(0, Ease.SMOOTH, READY),
            key(10, Ease.SMOOTH, -8, -7, 8, 0, 8, 152, -46, -24, -4, 20, -74),
            key(18, Ease.SMOOTH, -26, -14, 8, 4, 22, 188, -26, -42, 2, 30, -74),
            key(22, Ease.SMOOTH, -29, -17, 9, 4, 25, 194, -24, -50, 4, 36, -76),
            key(24.5, Ease.FALL, 20, 45, -3, -28, -16, 257, 0, 0, 38, 62, -30),
            key(27, Ease.SETTLE, 17, 41, -2, -20, -14, 260, 0, -4, 32, 58, -30),
            key(34, Ease.SMOOTH, 18, 46, -4, -10, -14, 256, 0, 0, 20, 62, -58),
            key(44, Ease.SMOOTH, 0, 4, 0, 0, 0, 350, 10, -70, 0, 10, -85),
    };
    private static final Key[] SPIN = {
            new Key(0, Ease.SMOOTH, READY),
            key(10, Ease.SMOOTH, -40, 2, 0, 0, 30, 8, 82, -4, -8, 82, -4),
            key(24, Ease.SMOOTH, -122, -3, 5, 4, 65, 14, 80, -6, -14, 84, -6),
            key(28, Ease.SMOOTH, -130, -4, 6, 6, 68, 16, 78, -8, -16, 84, -8),
            key(30, Ease.FALL, -180 + 90 + SPIN_LEAD, 4, -4, 6, 10, SPIN_LEAD, 73, 0, -25, 16, -132),
            key(36, Ease.SMOOTH, 180 + 90 + SPIN_LEAD, 4, -4, 6, 10, SPIN_LEAD, 73, 0, -25, 14, -135),
            key(40, Ease.SETTLE, 378, 9, -5, 10, -12, -25, 58, -20, -10, 30, -80),
            key(52, Ease.SMOOTH, 360, 4, 0, 0, 0, -10, 10, -70, 0, 10, -85),
    };
    private static final Key[] CRUSH = {
            new Key(0, Ease.SMOOTH, READY),
            key(12, Ease.SMOOTH, 0, 9, 0, 6, 0, -78, -24, -92, -78, -24, -92),
            key(32, Ease.SMOOTH, 0, -15, 0, 14, 0, -166, 3, -18, -166, 3, -18),
            key(38, Ease.SMOOTH, 0, -20, 0, 18, 0, -174, 3, -34, -174, 3, -34),
            key(40.5, Ease.FALL, 0, 55, 0, -40, 0, -119, 3, 0, -120, 3, 0),
            key(43, Ease.SETTLE, 0, 50, 0, -30, 0, -116, 3, -4, -117, 3, -4),
            key(54, Ease.SMOOTH, 0, 56, 0, 0, 0, -121, 4, 0, -122, 4, 0),
            key(72, Ease.SMOOTH, 0, 4, 0, 0, 0, -10, 10, -70, 0, 10, -85),
    };

    private SparringPoses() {}

    private static Key key(double tick, Ease ease, float... pose) {
        return new Key((float) tick, ease, pose);
    }

    /** Between two attacks. */
    static void rest(float[] out) {
        System.arraycopy(READY, 0, out, 0, SIZE);
    }

    static void attack(SparringMove move, float ticks, float[] out) {
        Key[] keys = switch (move) {
            case SLAM -> SLAM;
            case SPIN -> SPIN;
            case CRUSH -> CRUSH;
        };
        int next = 1;
        while (next < keys.length - 1 && ticks > keys[next].tick) {
            next++;
        }
        Key from = keys[next - 1], to = keys[next];
        float t = to.ease.apply(Mth.clamp((ticks - from.tick) / (to.tick - from.tick), 0, 1));
        for (int i = 0; i < SIZE; i++) {
            out[i] = Mth.lerp(t, from.pose[i], to.pose[i]);
        }
        BeastMove rules = move.move();
        if (move == SparringMove.SPIN && ticks >= rules.hitsFrom() && ticks <= rules.hitsTo() + 1) {
            out[TURN] = (float) rules.angle(ticks) + 90 + SPIN_LEAD;
        }
    }

    /** From asleep, 0, to this pose, 1. */
    static void wake(float awake, float[] pose) {
        for (int i = 0; i < SIZE; i++) {
            pose[i] = Mth.lerp(awake, ASLEEP[i], pose[i]);
        }
    }
}
