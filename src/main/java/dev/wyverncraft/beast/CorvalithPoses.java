package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithThought;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * How the Corvalith holds itself, in degrees added to its standing pose. They follow the ticks of {@link CorvalithMove}. The model shows them
 * and {@link CorvalithSkeleton} places what can be hit from the same numbers, so that a blade meets what the eye sees.
 */
public final class CorvalithPoses {
    /**
     * Pixels the body goes down, the legs folding under it. Body, neck and head nod down, jaw opens. Each length of the tail
     * goes up, then to the left. The right thigh and shin swing backwards, then the left ones. The arms swing backwards. The neck and the
     * head look to the left together, the head leans to its left. The whole beast rolls on its left side.
     */
    public static final int DOWN = 0, BODY = 1, NECK = 2, HEAD = 3, JAW = 4, TAIL = 5, WAG = 6, RIGHT = 7, LEFT = 9, ARMS = 11, LOOK = 12,
            LEAN = 13, ROLL = 14, SIZE = 15;
    /** Degrees each joint of a leg folds for each pixel the body goes down, so that the feet stay on the ground. */
    private static final float FOLD = 5.7f;
    /** Ticks to take the pose of a thought, and to leave it. */
    private static final float EASE = 7;
    /** Pixels between the middle of the body and the ground once it lies there. */
    private static final float LYING = 9;

    /** Channels left out at the end are 0. */
    private record Key(float tick, float... pose) {
        Key {
            pose = Arrays.copyOf(pose, SIZE);
        }
    }

    private static final Key STILL = new Key(0);

    private static final Key[] KICK = {STILL,
            new Key(8, 0, -14, 6, 8, 6, 6, 0, -30, 50, 4, 0, 20),
            new Key(11, 0, -22, 10, 12, 22, 9, 0, -72, -34, 6, 0, 40),
            new Key(14, 0, -20, 8, 12, 18, 8, 0, -68, -30, 6, 0, 36),
            new Key(26, STILL.pose)};
    private static final Key[] SWEEP = {STILL,
            new Key(14, 4, 8, -10, 6, 0, 4, 18, 0, 0, 0, 0, 20),
            new Key(19, 4, 10, -12, 4, 12, 6, 10, 0, 0, 0, 0, 30),
            new Key(23, 3, 8, -10, 4, 24, 5, -14, -10, 0, 10, 0, 45),
            new Key(29, 4, 8, -10, 4, 14, 3, -12, 0, 0, 0, 0, 30),
            new Key(44, STILL.pose)};
    private static final Key[] POUNCE = {STILL,
            new Key(12, 6, -4, 14, -8, 0, -14, 0, 0, 0, 0, 0, 25),
            new Key(18, 6.5f, -8, 18, -6, 8, -18, 0, 0, 0, 0, 0, 30),
            new Key(21, -2, -14, -4, 0, 26, -4, 0, 24, -20, 24, -20, 60),
            new Key(28, -1, -8, 0, 8, 30, 10, 0, -36, -48, -24, -40, 70),
            new Key(35, -1, 4, -6, 8, 26, 14, 0, -32, -52, -26, -46, 60),
            new Key(38, 6, 14, 6, -4, 8, 4, 0, 0, 0, 0, 0, 20),
            new Key(48, 5, 8, 10, -6, 4, -2, 0, 0, 0, 0, 0, 10),
            new Key(62, STILL.pose)};
    private static final Key[] SHARDS = {STILL,
            new Key(14, 0, -10, -14, 6, 24, 15, 0, 0, 0, 0, 0, 35),
            new Key(31, 0, -14, -18, 4, 32, 18, 0, 0, 0, 0, 0, 45),
            new Key(35.5f, 5, -8, 16, -4, 14, -21, 0, 0, 0, 0, 0, 10),
            new Key(52, 5, -8, 14, -4, 6, -20, 0, 0, 0, 0, 0, 10),
            new Key(66, STILL.pose)};
    private static final Key[] STAGGER = {STILL,
            new Key(6, 3, -16, -20, -10, 34, 12, 14, 0, 0, 0, 0, 50),
            new Key(18, 6.5f, 14, 26, 10, 20, -8, -6, 0, 0, 0, 0, 10),
            new Key(52, 6.5f, 12, 24, 14, 10, -10, 6, 0, 0, 0, 0, 6),
            new Key(70, STILL.pose)};

    /** On its left side, struggling, then up again. */
    private static final Key[] TOPPLE = {STILL,
            new Key(6, 1, -8, -16, -10, 30, 8, 10, -20, 10, 0, 0, 60, 0, 0, 14),
            new Key(16, 0, 4, 4, 4, 24, -2, 2, -30, 40, 16, 20, 20, 10, 0, 86),
            new Key(28, 0, 0, -10, 4, 18, 4, 7, -10, 40, -34, 50, 40, 20, 0, 82),
            new Key(40, 0, 2, 2, 0, 8, -2, 2, -40, 50, 14, 30, 20, 8, 0, 84),
            new Key(54, 0, 0, -12, 6, 20, 5, 7, -8, 30, -30, 54, 44, 24, 0, 82),
            new Key(66, 0, 2, 4, 0, 8, -2, 3, -34, 50, 10, 30, 20, 6, 0, 84),
            new Key(84, 6.5f, 10, 16, 6, 10, -8, 0, 0, 0, 0, 0, 30, 0, 0, 8),
            new Key(100, STILL.pose)};
    /** Its last fall. It stays on the last key. */
    private static final Key[] DEATH = {STILL,
            new Key(9, 2, -14, -20, -12, 36, 10, 8, 0, 0, 0, 0, 55, 0, 10, 0),
            new Key(20, 6, 8, 14, 6, 26, -8, 0, 0, 0, 0, 0, 20, 0, 0, 24),
            new Key(30, 2, 2, 10, 16, 20, -3, 1, -24, 34, 16, 22, 26, 4, 0, 88),
            new Key(35, 0, 2, 4, 12, 18, -1, 4, -20, 34, 12, 24, 32, 14, 0, 82),
            new Key(42, 0, 2, 12, 18, 16, -3, 7, -20, 34, 18, 20, 28, 24, 0, 86)};
    /** From here on it no longer moves. */
    public static final int DEATH_TICKS = 42;

    /** What a pose moves, by the names of {@code geometry/corvalith.json}. */
    public interface Bones {
        /** @param x to the left, {@code y} down, in pixels */
        void move(String bone, float x, float y);

        /** Around the axes of the model, in degrees, added to those it already has. */
        void turn(String bone, float x, float y, float z);
    }

    /** The bone that carries all the others. */
    public static final String ROOT = "root";
    static final String[] TAILS = {"tail_0", "tail_1", "tail_2"};

    private CorvalithPoses() {}

    public static void move(CorvalithMove move, float ticks, float[] out) {
        at(switch (move) {
            case KICK -> KICK;
            case SWEEP, STUMP_SWEEP -> SWEEP;
            case POUNCE -> POUNCE;
            case SHARDS -> SHARDS;
            case STAGGER -> STAGGER;
            case TOPPLE -> TOPPLE;
        }, ticks, out);
    }

    public static void death(float ticks, float[] out) {
        at(DEATH, ticks, out);
    }

    private static void at(Key[] keys, float ticks, float[] out) {
        int next = 1;
        while (next < keys.length - 1 && ticks > keys[next].tick) {
            next++;
        }
        Key from = keys[next - 1], to = keys[next];
        float t = smooth((ticks - from.tick) / (to.tick - from.tick));
        for (int i = 0; i < SIZE; i++) {
            out[i] = Mth.lerp(t, from.pose[i], to.pose[i]);
        }
    }

    /** @param length in ticks: it starts and ends standing still */
    public static void thought(CorvalithThought thought, float ticks, float length, float[] out) {
        Arrays.fill(out, 0);
        float part = Mth.clamp(ticks / length, 0, 1);
        switch (thought) {
            case WATCH -> {
                // Its head leans to one side, then jerks to the other, like a bird that judges a distance.
                out[DOWN] = 1;
                out[LEAN] = 15 - 28 * smooth((part - 0.45f) * 8);
                out[ARMS] = 6;
                out[WAG] = 3 * Mth.sin(ticks * 0.16f);
            }
            case LOOK_AROUND -> {
                out[LOOK] = 58 * Mth.sin(part * Mth.TWO_PI);
                out[NECK] = -3;
                out[HEAD] = 3;
                out[JAW] = 7 * Math.max(0, Mth.sin(ticks * 0.5f));
                out[WAG] = -8 * Mth.sin(part * Mth.TWO_PI);
            }
            case PREEN -> {
                out[DOWN] = 1.5f;
                out[LOOK] = 98;
                out[NECK] = 13 + 2.5f * Mth.sin(ticks * 0.35f);
                out[HEAD] = 22 + 6 * Mth.sin(ticks * 1.1f);
                out[JAW] = 6 + 6 * Mth.sin(ticks * 1.1f);
                out[ARMS] = 18;
                out[WAG] = 6;
            }
            case SIDESTEP_LEFT, SIDESTEP_RIGHT -> {
                out[DOWN] = 2;
                out[NECK] = 5;
                out[HEAD] = -6;
                out[JAW] = 8;
                out[ARMS] = 22;
                out[WAG] = thought == CorvalithThought.SIDESTEP_LEFT ? -7 : 7;
            }
            case CATCH_BREATH -> {
                float breath = Mth.sin(ticks * 0.42f);
                out[DOWN] = 4 + 0.6f * breath;
                out[BODY] = 6 + 1.5f * breath;
                out[NECK] = 12 + 3 * breath;
                out[HEAD] = -8;
                out[JAW] = 15 + 5 * breath;
                out[TAIL] = -5;
                out[ARMS] = 12 + 4 * breath;
            }
        }
        float held = smooth(Math.min(ticks, length - ticks) / EASE);
        for (int i = 0; i < SIZE; i++) {
            out[i] *= held;
        }
    }

    /** Puts bones in this pose. {@code turned}: degrees that the whole body has turned to the left. */
    public static void apply(float[] pose, float turned, Bones bones) {
        // It rolls around the middle of its body, which goes down to the ground meanwhile.
        float roll = pose[ROLL], down = 23 - LYING - 1;
        bones.turn(ROOT, 0, -turned, roll);
        bones.move(ROOT, Mth.sin(roll * Mth.DEG_TO_RAD), 1 + down * roll / 90 - Mth.cos(roll * Mth.DEG_TO_RAD));
        bones.move("body", 0, pose[DOWN]);
        bones.turn("body", pose[BODY], 0, 0);
        bones.turn("neck", pose[NECK], pose[LOOK] * -0.45f, 0);
        bones.turn("head", pose[HEAD], pose[LOOK] * -0.55f, pose[LEAN]);
        bones.turn("jaw", pose[JAW], 0, 0);
        for (String length : TAILS) {
            bones.turn(length, pose[TAIL], pose[WAG], 0);
        }
        bend("right", pose, RIGHT, bones);
        bend("left", pose, LEFT, bones);
    }

    private static void bend(String side, float[] pose, int thigh, Bones bones) {
        float fold = pose[DOWN] * FOLD;
        bones.move(side + "_leg", 0, pose[DOWN]);
        bones.turn(side + "_leg", pose[thigh] - fold, 0, 0);
        bones.turn(side + "_shin", pose[thigh + 1] + 2 * fold, 0, 0);
        bones.turn(side + "_foot", -(pose[thigh] + pose[thigh + 1]) * 0.8f - fold, 0, 0);
        bones.turn(side + "_arm", pose[ARMS], 0, 0);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
