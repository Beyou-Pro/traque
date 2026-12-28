package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSkeleton.Bone;
import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/**
 * How the Galevolt holds itself. They follow the ticks of {@link GalevoltMove}. The model shows them and {@link BeastSkeleton} places what can be hit
 * from the same numbers.
 *
 * <p>Its wings are its front legs. Folded, their knuckles stand on the ground and the arms bend by themselves to reach it. Open, they are
 * pointed by angles from its chest. {@link #OPEN} goes from one to the other. With 0 everywhere it stands as tools/make_galevolt.py made it.
 */
public final class GalevoltPoses implements BeastPoses<GalevoltMove, BeastThought> {
    public static final GalevoltPoses POSES = new GalevoltPoses();

    /**
     * Pixels the body goes down. Degrees its front goes down, around its hips. The back nods, then turns to the left. The neck and the head nod
     * down, look to the left together, the head leans to its left, the jaw opens. The tail goes up, then to the left.
     */
    public static final int DOWN = 0, PITCH = 1, SPINE = 2, SIDE = 3, NECK = 4, HEAD = 5, LOOK = 6, LEAN = 7, JAW = 8, TAIL = 9, WAG = 10;
    /** From 0 to 1: the horns fold in front of the muzzle, and the organs come out of the neck. */
    public static final int HORNS = 11, ORGANS = 12;
    /** From 0 to 1: the legs and the folded wings hang from the body instead of standing on the ground. */
    public static final int HELD = 13;
    /** The whole beast rolls to its left around the middle of its body, and goes down by these pixels. */
    public static final int ROLL = 14, SINK = 15;
    /** Four numbers for each hind leg: pixels the foot goes forward and up, degrees its toes go down, and degrees the leg opens outwards. */
    public static final int RIGHT_LEG = 16, LEFT_LEG = 20;
    public static final int STEP = 0, LIFT = 1, PAW = 2, OUT = 3;
    /**
     * For each wing. Folded: pixels its hand goes forward ({@link #STEP}), up ({@link #LIFT}) and outwards ({@link #APART}). From 0 to 1, how open it is.
     * Then, open: degrees it goes up, forward, its tip goes up more than the rest, and its blade turns down.
     */
    public static final int RIGHT_WING = 24, LEFT_WING = 32, SIZE = 40;
    public static final int APART = 2, OPEN = 3, RAISE = 4, SWING = 5, FLEX = 6, TWIST = 7;

    // Only in the keys below. Channels of both sides at once, then how much it flies or runs meanwhile, see fly and walk.
    private static final int WINGS = 100, LEGS = 200, AIR = SIZE, EFFORT = SIZE + 1, SPEED = SIZE + 2, RUNS = SIZE + 3, KEY_SIZE = SIZE + 4;
    /** How far its wing beats and its steps go in one tick. */
    private static final float BEATS = 0.4f, STEPS = 0.55f;

    private static final int DEATH_TICKS = 50;
    /** When its body hits the ground, dying. */
    public static final int FALLS_AT = 32;
    /** Pixels between the middle of the body and the origin of the model, and down to the place where it lies on its side. */
    private static final float MIDDLE = -9, LIES = 12;

    // The poses

    private record Key(float tick, float[] pose) {
        /** The same pose at another moment. */
        Key at(float tick) {
            return new Key(tick, pose);
        }
    }

    /** @param channels each one followed by its value: the others are 0 */
    private static Key key(float tick, float... channels) {
        return and(tick, new Key(0, new float[KEY_SIZE]), channels);
    }

    /** The same pose with some channels changed. */
    private static Key and(float tick, Key like, float... channels) {
        float[] pose = like.pose.clone();
        for (int i = 0; i < channels.length; i += 2) {
            int channel = (int) channels[i];
            float value = channels[i + 1];
            if (channel >= LEGS) {
                pose[channel - LEGS + RIGHT_LEG] = pose[channel - LEGS + LEFT_LEG] = value;
            } else if (channel >= WINGS) {
                pose[channel - WINGS + RIGHT_WING] = pose[channel - WINGS + LEFT_WING] = value;
            } else {
                pose[channel] = value;
            }
        }
        return new Key(tick, pose);
    }

    /** The same on the other side. */
    private static Key mirrored(Key key) {
        float[] pose = key.pose.clone();
        for (int channel : new int[] {SIDE, LOOK, LEAN, WAG, ROLL}) {
            pose[channel] *= -1;
        }
        swap(key.pose, pose, RIGHT_LEG, LEFT_LEG, 4);
        swap(key.pose, pose, RIGHT_WING, LEFT_WING, 8);
        return new Key(key.tick, pose);
    }

    private static void swap(float[] from, float[] to, int one, int other, int size) {
        System.arraycopy(from, one, to, other, size);
        System.arraycopy(from, other, to, one, size);
    }

    private static Key[] mirrored(Key[] keys) {
        return Arrays.stream(keys).map(GalevoltPoses::mirrored).toArray(Key[]::new);
    }

    private static final Key STILL = key(0);

    private static Key roaring(float tick, float lean) {
        return key(tick, DOWN, 1, PITCH, -25, SPINE, -2, NECK, 4, HEAD, -8, LEAN, lean, JAW, 44, TAIL, 2, WAG, lean / 2, LEGS + OUT, 4, LEGS + STEP, 3,
                WINGS + OPEN, 1, WINGS + RAISE, 26 + lean / 3, WINGS + SWING, 4, WINGS + FLEX, 10);
    }

    private static final Key[] ROAR = {STILL,
            key(10, DOWN, 8, PITCH, 7, NECK, 18, HEAD, 4, JAW, 5, TAIL, 2, WINGS + STEP, 4, WINGS + APART, 4),
            roaring(GalevoltMove.CRIES, 0), roaring(22, 7), roaring(26, -7), roaring(30, 6), roaring(GalevoltMove.CRIES_TO, 0), key(50)};

    /** The left wing is open behind, close to the ground. */
    private static final Key SWEEPS = key(14, DOWN, 5, PITCH, 2, SIDE, 17, LOOK, -14, LEAN, -8, NECK, 6, HEAD, -4, JAW, 14, WAG, 8, RIGHT_WING + APART, 7, RIGHT_WING + STEP, 5,
            LEFT_WING + OPEN, 1, LEFT_WING + RAISE, 14, LEFT_WING + SWING, -28, LEFT_WING + FLEX, 10, LEFT_LEG + STEP, -4, RIGHT_LEG + STEP, 3);
    private static final Key[] LEFT_SWEEP = {STILL, and(7, SWEEPS, LEFT_WING + OPEN, 0.55f, LEFT_WING + RAISE, 26, LEFT_WING + SWING, 0, SIDE, 8), SWEEPS,
            and(18, SWEEPS, SIDE, 10, DOWN, 8, LEFT_WING + RAISE, -15, LEFT_WING + SWING, -6, LEFT_WING + FLEX, 0, JAW, 26),
            and(22, SWEEPS, SIDE, -22, LOOK, 10, LEAN, 6, DOWN, 9, JAW, 34, WAG, -9, LEFT_WING + RAISE, -13, LEFT_WING + SWING, 100, LEFT_WING + FLEX, -2,
                    RIGHT_WING + STEP, -2, LEFT_LEG + STEP, 3, RIGHT_LEG + STEP, -4),
            and(28, SWEEPS, SIDE, -20, LOOK, 8, LEAN, 0, DOWN, 7, JAW, 16, WAG, -6, LEFT_WING + RAISE, -8, LEFT_WING + SWING, 96, RIGHT_WING + STEP, -2, LEFT_LEG + STEP, 2),
            and(36, SWEEPS, SIDE, -7, LOOK, 0, LEAN, 0, DOWN, 4, JAW, 4, WAG, 0, LEFT_WING + OPEN, 0.4f, LEFT_WING + RAISE, 14, LEFT_WING + SWING, 40, LEFT_LEG + STEP, 0),
            key(44)};
    private static final Key[] RIGHT_SWEEP = mirrored(LEFT_SWEEP);

    /** The left wing is up. */
    private static final Key RAISED = key(16, DOWN, 1, PITCH, -13, SIDE, -8, LOOK, 6, ROLL, -5, NECK, 8, HEAD, 0, JAW, 18, TAIL, 2, WAG, -5, RIGHT_WING + APART, 8,
            LEFT_WING + OPEN, 1, LEFT_WING + RAISE, 74, LEFT_WING + SWING, 20, LEFT_WING + FLEX, 4, RIGHT_LEG + OUT, 5);
    /** It is on the ground, in front. */
    private static final Key FALLEN = key(26, DOWN, 9, PITCH, 7, SIDE, -4, LEAN, 8, NECK, 2, HEAD, -8, JAW, 30, TAIL, 4, WAG, 5, RIGHT_WING + APART, 6, RIGHT_WING + STEP, -3,
            LEFT_WING + OPEN, 1, LEFT_WING + RAISE, -13, LEFT_WING + SWING, 62, LEFT_WING + FLEX, -3, LEFT_LEG + STEP, 4);
    private static final Key[] LEFT_SLAM = {STILL, and(7, RAISED, LEFT_WING + OPEN, 0.6f, LEFT_WING + RAISE, 30, LEFT_WING + SWING, 10, PITCH, -4, ROLL, -3), RAISED,
            and(22, RAISED, LEFT_WING + RAISE, 80, PITCH, -16), FALLEN, and(30, FALLEN, DOWN, 7, JAW, 20), and(42, FALLEN, DOWN, 8, JAW, 10, HEAD, 0),
            and(51, FALLEN, DOWN, 4, LEAN, 0, JAW, 4, LEFT_WING + OPEN, 0.4f, LEFT_WING + RAISE, 16, LEFT_WING + SWING, 30), key(62)};
    private static final Key[] RIGHT_SLAM = mirrored(LEFT_SLAM);

    private static final Key CHARGING = key(26, DOWN, 5, PITCH, 5, NECK, 18, HEAD, -14, HORNS, 1, JAW, 8, TAIL, 4, RUNS, 1);
    private static final Key[] HORN_CHARGE = {STILL,
            key(8, DOWN, 2, PITCH, -8, NECK, -8, HEAD, 0, JAW, 20, HORNS, 0.15f, WINGS + APART, 3),
            key(17, DOWN, 9, PITCH, 6, NECK, 18, HEAD, -10, JAW, 4, HORNS, 1, TAIL, 5, WINGS + STEP, 7, WINGS + APART, 4, LEGS + STEP, 5),
            key(22, DOWN, 11, PITCH, 7, NECK, 20, HEAD, -12, JAW, 4, HORNS, 1, TAIL, 6, WINGS + STEP, 8, WINGS + APART, 4, LEGS + STEP, 6),
            CHARGING, CHARGING.at(40), and(45, CHARGING, RUNS, 0, PITCH, -5, DOWN, 6, NECK, -4, JAW, 26, HEAD, -14, WINGS + STEP, 11, WINGS + APART, 5, LEGS + STEP, 9),
            key(54, DOWN, 6, PITCH, 3, NECK, 10, JAW, 12, HORNS, 0.5f, WINGS + STEP, 4, LEGS + STEP, 4), key(74)};

    /** Its hips turn and its tail is on the other side. */
    private static final Key[] TAIL_SWEEP = {STILL,
            key(14, DOWN, 6, PITCH, 1, SIDE, 14, LOOK, 34, NECK, 4, HEAD, -5, JAW, 12, TAIL, 2, WAG, 13, WINGS + APART, 4, LEFT_WING + STEP, -3, RIGHT_WING + STEP, 5, LEFT_LEG + STEP, 4),
            key(18, DOWN, 9, PITCH, -3, SIDE, -8, LOOK, -20, HEAD, -4, JAW, 28, TAIL, -2, WAG, -4, WINGS + APART, 9, WINGS + LIFT, 2, LEGS + OUT, 6),
            key(27, DOWN, 9, PITCH, -3, SIDE, -12, LOOK, -26, HEAD, -4, JAW, 28, TAIL, -2, WAG, -9, WINGS + APART, 9, LEGS + OUT, 6),
            key(36, DOWN, 6, PITCH, 1, SIDE, -5, LOOK, -10, NECK, 4, JAW, 10, WAG, -10, WINGS + APART, 4), key(54)};

    private static final Key[] LEAP = {STILL,
            key(12, DOWN, 12, PITCH, 2, NECK, 4, HEAD, -8, JAW, 8, TAIL, 5, WINGS + OPEN, 0.5f, WINGS + RAISE, 25, WINGS + SWING, -10, LEGS + STEP, 4),
            key(17, DOWN, 9, PITCH, -14, NECK, 6, JAW, 16, TAIL, 4, WINGS + OPEN, 1, WINGS + RAISE, 58, LEGS + STEP, 2),
            key(21, AIR, 1, EFFORT, 0, SPEED, 0.2f, JAW, 20, WINGS + RAISE, -34),
            key(30, AIR, 1, EFFORT, 0, SPEED, 0.3f, ROLL, 24, PITCH, -8, SIDE, 12, JAW, 26, RIGHT_WING + RAISE, 62, RIGHT_WING + SWING, 14, LEFT_WING + RAISE, 6, LEFT_WING + SWING, -10),
            key(34, AIR, 0.8f, EFFORT, 0, SPEED, 0.5f, ROLL, 10, PITCH, 10, JAW, 34, RIGHT_WING + OPEN, 0.2f, LEFT_WING + OPEN, 0.1f, RIGHT_WING + RAISE, 66, RIGHT_WING + SWING, 30),
            mirrored(FALLEN).at(38), and(43, mirrored(FALLEN), DOWN, 11, JAW, 18), and(54, mirrored(FALLEN), DOWN, 8, JAW, 8, HEAD, 0),
            and(61, mirrored(FALLEN), DOWN, 4, LEAN, 0, JAW, 4, RIGHT_WING + OPEN, 0.4f, RIGHT_WING + RAISE, 16, RIGHT_WING + SWING, 30), key(70)};

    /** Both hands hold what is below its head. */
    private static final Key PINNING = key(20, DOWN, 9, PITCH, 8, NECK, 6, HEAD, 6, JAW, 24, TAIL, 5, WINGS + STEP, 9, WINGS + APART, -6, LEGS + STEP, 5);
    private static final Key[] PIN = {STILL,
            key(8, DOWN, 8, PITCH, 4, NECK, 2, HEAD, -6, JAW, 10, TAIL, 4, WINGS + STEP, 3, LEGS + STEP, 4),
            key(16, DOWN, 1, PITCH, -30, NECK, 16, HEAD, 6, JAW, 34, TAIL, 2, WINGS + OPEN, 0.8f, WINGS + RAISE, 42, WINGS + SWING, 40, WINGS + FLEX, 10, LEGS + STEP, 4),
            PINNING, and(28, PINNING, NECK, 0, HEAD, 10, JAW, 14), and(32, PINNING, PITCH, 4, NECK, -14, HEAD, 12, JAW, 40),
            and(GalevoltMove.BITES, PINNING, PITCH, 11, NECK, 26, HEAD, 8, JAW, 4), and(39, PINNING, PITCH, 10, NECK, 22, HEAD, 6, JAW, 6, LEAN, 12, HORNS, 0.4f),
            and(44, PINNING, NECK, 18, HEAD, 4, JAW, 10, LEAN, -10, HORNS, 1, ORGANS, 0.8f),
            and(GalevoltMove.SHOCKS, PINNING, PITCH, 10, NECK, 24, HEAD, 10, JAW, 30, HORNS, 1, ORGANS, 1), and(54, PINNING, NECK, 22, HEAD, 8, JAW, 26, HORNS, 1, ORGANS, 1, LEAN, 5),
            and(GalevoltMove.RELEASES, PINNING, DOWN, 3, PITCH, -8, NECK, -14, HEAD, -10, JAW, 38, HORNS, 0.5f, ORGANS, 0.5f, WINGS + APART, 0, WINGS + STEP, 6),
            key(68, DOWN, 4, PITCH, 1, NECK, 4, JAW, 12), key(84)};

    private static final Key[] DISCHARGE = {STILL,
            key(12, DOWN, 9, PITCH, 7, SPINE, 2, NECK, 24, HEAD, 10, JAW, 4, TAIL, 4, ORGANS, 0.6f, WINGS + APART, -4, WINGS + STEP, -2),
            key(16, DOWN, 11, PITCH, 8, SPINE, 3, NECK, 28, HEAD, 12, JAW, 4, TAIL, 5, ORGANS, 1, WINGS + APART, -4, WINGS + STEP, -2),
            key(20, DOWN, -1, PITCH, -20, NECK, -2, HEAD, -10, JAW, 42, TAIL, 5, ORGANS, 1, WINGS + OPEN, 1, WINGS + RAISE, 34, WINGS + FLEX, 12),
            key(26, DOWN, 1, PITCH, -17, NECK, 0, HEAD, -8, JAW, 34, TAIL, 4, ORGANS, 0.9f, WINGS + OPEN, 1, WINGS + RAISE, 26, WINGS + FLEX, 4),
            key(34, DOWN, 5, PITCH, -3, NECK, 8, JAW, 12, ORGANS, 0.2f, WINGS + OPEN, 0.4f, WINGS + RAISE, 12), key(46)};

    private static final Key AIMING = key(30, DOWN, 7, PITCH, 1, NECK, 12, HEAD, -9, HORNS, 1, ORGANS, 1, JAW, 8, TAIL, 5, WINGS + APART, 9, WINGS + STEP, 5, LEGS + STEP, 4, LEGS + OUT, 4);

    private static Key firing(float tick, Key from, float shake) {
        return and(tick, from, JAW, 38, DOWN, 9 + shake, PITCH, from.pose[PITCH] - 1 + shake, LEAN, 3 * shake, WINGS + STEP, 8);
    }

    private static Key gathering(float tick, float shake) {
        return and(tick, AIMING, DOWN, 7 + shake, PITCH, 1 - shake, LEAN, 2 * shake, JAW, 8 + 6 * Math.abs(shake), WINGS + STEP, 5 + shake);
    }

    private static final Key[] BEAM = {STILL,
            key(14, DOWN, 1, PITCH, -9, NECK, -6, HEAD, 2, JAW, 22, ORGANS, 0.4f, HORNS, 0.1f, TAIL, 3, WINGS + APART, 5, WINGS + STEP, 3), AIMING,
            gathering(38, 0.3f), gathering(45, -0.4f), gathering(52, 0.5f), gathering(58, -0.6f), gathering(64, 0.8f), gathering(70, -0.9f), gathering(75, 1), gathering(80, -1),
            and(84, AIMING, DOWN, 9, NECK, 14, HEAD, -11), and(89, AIMING, DOWN, 5, PITCH, -4, NECK, 6, HEAD, 0, JAW, 4),
            firing(92, AIMING, 0), firing(96, AIMING, 1), firing(100, AIMING, -1), firing(104, AIMING, 1), firing(108, AIMING, -1), firing(112, AIMING, 1),
            firing(116, AIMING, -1), firing(120, AIMING, 1), firing(124, AIMING, -1), firing(128, AIMING, 1), firing(132, AIMING, 0),
            and(139, AIMING, DOWN, 8, NECK, 22, HEAD, 0, JAW, 18, ORGANS, 0.4f, HORNS, 0.7f), key(152, DOWN, 5, PITCH, 2, NECK, 14, JAW, 12, WINGS + APART, 4), key(168)};

    /** Its blades are in the ground, far on each side. */
    private static final Key ANCHORED = key(24, DOWN, 9, PITCH, 3, NECK, 10, HEAD, -6, JAW, 8, TAIL, 4, WINGS + OPEN, 0.85f, WINGS + RAISE, -13, WINGS + SWING, 22, LEGS + OUT, 7, LEGS + STEP, 4);
    private static final Key[] ULTIMATE = {STILL,
            key(12, DOWN, 0, PITCH, -16, NECK, 2, HEAD, -4, JAW, 26, WINGS + OPEN, 0.9f, WINGS + RAISE, 44, WINGS + SWING, 8), ANCHORED,
            and(42, ANCHORED, TAIL, 9, DOWN, 10, ORGANS, 0.1f), and(56, ANCHORED, TAIL, 8, DOWN, 9, WAG, 2, ORGANS, 0.4f, NECK, 4), and(70, ANCHORED, TAIL, 9, DOWN, 10, WAG, -2, ORGANS, 0.7f, NECK, 0),
            and(94, ANCHORED, TAIL, 8, PITCH, -5, NECK, -8, HEAD, 0, JAW, 30, ORGANS, 1), and(114, ANCHORED, TAIL, 8, PITCH, -4, NECK, -4, JAW, 16, ORGANS, 1, HORNS, 0.5f),
            and(132, ANCHORED, TAIL, 8, DOWN, 11, NECK, 13, HEAD, -13, JAW, 4, ORGANS, 1, HORNS, 1), and(140, ANCHORED, TAIL, 9, DOWN, 7, PITCH, -5, NECK, 4, HEAD, 0, JAW, 4, ORGANS, 1, HORNS, 1),
            blasting(144, 0), blasting(148, 1), blasting(152, -1), blasting(156, 1), blasting(160, -1), blasting(164, 1), blasting(168, -1), blasting(172, 1),
            blasting(176, -1), blasting(180, 1), blasting(184, -1), blasting(188, 1), blasting(192, -1), blasting(196, 1), blasting(200, -1), blasting(204, 0),
            and(214, ANCHORED, DOWN, 12, PITCH, 6, NECK, 24, HEAD, 4, JAW, 20, HORNS, 0.3f, TAIL, -1, WINGS + OPEN, 0.5f, WINGS + RAISE, 14), key(232)};

    private static Key blasting(float tick, float shake) {
        return and(tick, ANCHORED, DOWN, 11 + shake, PITCH, 4 + shake, NECK, 13, HEAD, -12, LEAN, 4 * shake, JAW, 44, TAIL, 7, WAG, 2 * shake, HORNS, 1, ORGANS, 1, WINGS + FLEX, 5 * shake);
    }

    private static Key panting(float tick, float breath) {
        return key(tick, DOWN, 12 - 2 * breath, PITCH, 7 - 2 * breath, NECK, 27 - 5 * breath, HEAD, 0, JAW, 14 + 10 * breath, TAIL, -2, LEAN, 4 * breath, WINGS + APART, 9, WINGS + STEP, 5, LEGS + OUT, 5);
    }

    private static final Key[] EXHAUSTED = {STILL, panting(14, 0), panting(26, 1), panting(38, 0), panting(50, 1), panting(62, 0), panting(74, 1), panting(86, 0), panting(98, 1),
            panting(110, 0), key(124, DOWN, 5, PITCH, -3, NECK, 4, HEAD, -6, JAW, 24, WINGS + APART, 4), key(140)};

    private static final Key[] STAGGER = {STILL,
            key(6, DOWN, 3, PITCH, -12, SIDE, 9, NECK, -10, HEAD, -14, LOOK, 30, LEAN, 14, JAW, 40, TAIL, 5, WAG, 7, ROLL, 5, LEFT_WING + STEP, -4, LEFT_WING + APART, 6, RIGHT_WING + LIFT, 9, RIGHT_WING + STEP, 8),
            key(17, DOWN, 9, PITCH, 7, SIDE, -5, NECK, 14, LOOK, -18, LEAN, -10, JAW, 20, TAIL, -2, WAG, -5, WINGS + APART, 8, RIGHT_WING + STEP, 4),
            key(40, DOWN, 9, PITCH, 6, NECK, 17, HEAD, 4, LOOK, 12, JAW, 14, TAIL, -2, WAG, 4, WINGS + APART, 6), key(60)};

    /** On its left side. */
    private static final Key LYING = key(5, ROLL, 72, SINK, LIES, HELD, 1, NECK, 18, HEAD, 4, LEAN, -50, JAW, 26, WAG, -3, LEFT_WING + OPEN, 0.9f, LEFT_WING + RAISE, 92, LEFT_WING + SWING, -8, RIGHT_WING + OPEN, 0.45f, RIGHT_WING + RAISE, 5, RIGHT_WING + SWING, 10,
            RIGHT_LEG + STEP, 5, RIGHT_LEG + LIFT, 6, LEFT_LEG + STEP, -4, LEFT_LEG + LIFT, 5, LEFT_LEG + OUT, -14);
    private static final Key TUMBLING = key(12, AIR, 1, EFFORT, 0, SPEED, 0.7f, ROLL, 42, PITCH, 14, NECK, -14, HEAD, -10, JAW, 40, WAG, 5, LEFT_WING + RAISE, 52, LEFT_WING + FLEX, 24, RIGHT_WING + RAISE, 34, RIGHT_WING + FLEX, 30,
            LEFT_LEG + STEP, 14, RIGHT_LEG + STEP, 6);
    private static final Key[] FALL = {key(0, AIR, 1, EFFORT, 0.6f), and(6, TUMBLING, ROLL, 16, PITCH, -14, LEFT_WING + RAISE, 26), TUMBLING, TUMBLING.at(1000)};

    private static final Key[] CRASH = {TUMBLING.at(0), LYING, and(9, LYING, SINK, LIES - 3, JAW, 34, RIGHT_WING + RAISE, 26), and(14, LYING, NECK, 24, JAW, 16),
            and(30, LYING, NECK, -4, SIDE, 6, JAW, 34, WAG, 4, RIGHT_WING + RAISE, 34, RIGHT_LEG + STEP, 16, LEFT_LEG + STEP, -10),
            and(42, LYING, NECK, 20, SIDE, -4, JAW, 14, WAG, -5, RIGHT_WING + RAISE, 0, RIGHT_LEG + STEP, -8, LEFT_LEG + STEP, 8),
            and(54, LYING, NECK, -4, SIDE, 6, JAW, 32, WAG, 4, RIGHT_WING + RAISE, 38, RIGHT_LEG + STEP, 14, LEFT_LEG + STEP, -8),
            and(66, LYING, NECK, 20, JAW, 14, RIGHT_WING + RAISE, 6), and(76, LYING, NECK, 6, JAW, 24, ROLL, 78, RIGHT_WING + RAISE, 40, RIGHT_LEG + STEP, 14),
            and(86, LYING, ROLL, 30, SINK, -3, LEAN, -20, NECK, 12, JAW, 20, HELD, 0.75f, LEFT_WING + OPEN, 0, LEFT_WING + RAISE, 40, LEFT_WING + LIFT, 8, RIGHT_WING + OPEN, 0.3f, RIGHT_WING + RAISE, 0, RIGHT_LEG + LIFT, 0, LEFT_LEG + LIFT, 8),
            panting(0, 0).at(96), and(106, panting(0, 1), DOWN, 7), key(120)};

    private static final Key[] TAKEOFF = {STILL,
            key(8, DOWN, 9, PITCH, 1, NECK, 4, HEAD, -8, JAW, 6, TAIL, 4, WINGS + OPEN, 0.5f, WINGS + RAISE, 26, LEGS + STEP, 4),
            key(13, DOWN, 12, PITCH, -8, NECK, 10, HEAD, -4, JAW, 8, TAIL, 5, WINGS + OPEN, 1, WINGS + RAISE, 60, WINGS + FLEX, -8, LEGS + STEP, 4),
            key(GalevoltMove.RISES + 3, AIR, 0.5f, EFFORT, 0, DOWN, -4, PITCH, -6, JAW, 14, WINGS + OPEN, 0.5f, WINGS + RAISE, -18, WINGS + FLEX, 12),
            key(26, AIR, 1, EFFORT, 0.9f, SPEED, 0), key(36, AIR, 1, EFFORT, 1, SPEED, 0)};

    private static final Key[] LANDING = {key(0, AIR, 1, EFFORT, 0.7f), key(12, AIR, 1, EFFORT, 1, PITCH, -8, LEGS + STEP, 6, JAW, 10),
            key(20, AIR, 0.7f, EFFORT, 0.6f, PITCH, -12, WINGS + OPEN, 0.3f, WINGS + RAISE, 16, LEGS + STEP, 6),
            key(GalevoltMove.TOUCHES, DOWN, 7, PITCH, -14, NECK, 10, JAW, 12, WINGS + OPEN, 1, WINGS + RAISE, 30, LEGS + STEP, 5),
            key(31, DOWN, 9, PITCH, 4, NECK, 6, HEAD, -6, JAW, 10, TAIL, 3, WINGS + OPEN, 0.1f, WINGS + APART, 6, WINGS + STEP, 3, LEGS + STEP, 4), key(40)};

    private static final Key HOVERING = key(0, AIR, 1, EFFORT, 0.7f), SKY_AIM = and(24, HOVERING, HORNS, 1, ORGANS, 1, JAW, 8, NECK, 6, HEAD, 2, PITCH, 8);
    private static Key shooting(float tick, float lean) {
        return and(tick, SKY_AIM, JAW, 40, PITCH, 10 + Math.abs(lean) / 4, LEAN, lean);
    }

    private static final Key[] AIR_BEAM = {HOVERING, and(12, HOVERING, PITCH, -8, NECK, -12, JAW, 24, ORGANS, 0.5f, HORNS, 0.1f), SKY_AIM,
            and(34, SKY_AIM, LEAN, 1), and(43, SKY_AIM, LEAN, -2, JAW, 14), and(51, SKY_AIM, LEAN, 2), and(58, SKY_AIM, LEAN, -3, JAW, 16), SKY_AIM.at(68),
            and(72, SKY_AIM, PITCH, -4, NECK, -2, JAW, 4), shooting(76, 0), shooting(81, 4), shooting(86, -4), shooting(91, 4), shooting(96, -4), shooting(101, 4), shooting(106, -4), shooting(110, 0),
            and(119, HOVERING, NECK, 12, JAW, 16, HORNS, 0.4f, ORGANS, 0.2f), HOVERING.at(132)};

    private static final Key[] DIVE = {HOVERING, and(10, HOVERING, EFFORT, 0.8f, PITCH, -10, JAW, 24),
            and(16, HOVERING, EFFORT, 0, PITCH, -16, ROLL, 16, JAW, 34, LEFT_WING + RAISE, 26, RIGHT_WING + RAISE, 60, RIGHT_WING + SWING, 16),
            key(24, AIR, 1, SPEED, 1, PITCH, 38, NECK, -10, ROLL, 18, JAW, 36, WINGS + SWING, -34, RIGHT_WING + RAISE, 40),
            key(28, AIR, 0.7f, SPEED, 1, PITCH, 14, ROLL, 6, JAW, 36, WINGS + OPEN, 0.2f, RIGHT_WING + RAISE, 50, RIGHT_WING + SWING, 40),
            mirrored(FALLEN).at(30), and(35, mirrored(FALLEN), DOWN, 11, JAW, 18), and(50, mirrored(FALLEN), DOWN, 8, JAW, 8, HEAD, 0),
            and(59, mirrored(FALLEN), DOWN, 4, LEAN, 0, JAW, 4, RIGHT_WING + OPEN, 0.4f, RIGHT_WING + RAISE, 16, RIGHT_WING + SWING, 30), key(68)};

    private static final Key GLIDING = key(18, AIR, 1, SPEED, 1, JAW, 30, PITCH, 2, WINGS + RAISE, -8, WINGS + SWING, 12, WINGS + TWIST, 16);
    private static final Key[] SWOOP = {HOVERING, and(8, HOVERING, EFFORT, 0.4f, PITCH, -8, WINGS + RAISE, 26, JAW, 12), key(14, AIR, 1, SPEED, 1, PITCH, 24, NECK, -10, JAW, 24, WINGS + SWING, -16),
            GLIDING, and(30, GLIDING, ROLL, 7), and(42, GLIDING, ROLL, -5), key(50, AIR, 1, EFFORT, 0.8f, SPEED, 0.5f, PITCH, -12), HOVERING.at(60)};

    /** Its last fall. It stays on the last key. */
    private static final Key[] DEATH = {STILL,
            key(12, DOWN, 1, PITCH, -24, NECK, -4, HEAD, -14, JAW, 46, TAIL, 4, WINGS + OPEN, 0.8f, WINGS + RAISE, 36, LEGS + STEP, 3),
            key(24, DOWN, 10, PITCH, 4, NECK, 8, JAW, 28, ROLL, 12, SINK, 1, WINGS + APART, 6, RIGHT_WING + OPEN, 0.4f, RIGHT_WING + RAISE, 26),
            LYING.at(FALLS_AT), and(37, LYING, SINK, LIES - 2, NECK, 10, JAW, 22, RIGHT_WING + RAISE, 20), and(DEATH_TICKS, LYING, NECK, 24, HEAD, 8, JAW, 16, RIGHT_WING + OPEN, 1, RIGHT_WING + RAISE, 116, RIGHT_WING + SWING, -14, RIGHT_WING + FLEX, 6)};

    private GalevoltPoses() {}

    @Override
    public int size() {
        return SIZE;
    }

    /** @param moment in the ordinary rhythm, see {@link GalevoltMove#moment} */
    @Override
    public void move(GalevoltMove move, float moment, float[] out) {
        at(switch (move) {
            case ROAR -> ROAR;
            case LEFT_SWEEP -> LEFT_SWEEP;
            case RIGHT_SWEEP -> RIGHT_SWEEP;
            case LEFT_SLAM -> LEFT_SLAM;
            case RIGHT_SLAM -> RIGHT_SLAM;
            case HORN_CHARGE -> HORN_CHARGE;
            case TAIL_SWEEP -> TAIL_SWEEP;
            case LEAP -> LEAP;
            case PIN -> PIN;
            case DISCHARGE -> DISCHARGE;
            case BEAM -> BEAM;
            case ULTIMATE -> ULTIMATE;
            case EXHAUSTED -> EXHAUSTED;
            case STAGGER -> STAGGER;
            case CRASH -> CRASH;
            case TAKEOFF -> TAKEOFF;
            case LANDING -> LANDING;
            case FALL -> FALL;
            case AIR_BEAM -> AIR_BEAM;
            case DIVE -> DIVE;
            case SWOOP -> SWOOP;
        }, moment, out);
        if (move == GalevoltMove.FALL && moment > 12) {
            // It struggles, as long as it falls.
            float struggle = Mth.sin((moment - 12) * 0.5f), other = Mth.sin((moment - 12) * 0.37f);
            out[ROLL] += 14 * other;
            out[WAG] += 6 * struggle;
            out[LEFT_WING + RAISE] += 16 * struggle;
            out[RIGHT_WING + RAISE] += 16 * other;
            out[LEFT_LEG + STEP] += 6 * other;
            out[RIGHT_LEG + STEP] -= 6 * struggle;
        }
    }

    private static void at(Key[] keys, float ticks, float[] out) {
        int next = 1;
        while (next < keys.length - 1 && ticks > keys[next].tick) {
            next++;
        }
        Key from = keys[next - 1], to = keys[next];
        float t = Mth.clamp((ticks - from.tick) / (to.tick - from.tick), 0, 1);
        t = t * t * (3 - 2 * t);
        float[] pose = new float[KEY_SIZE];
        for (int i = 0; i < KEY_SIZE; i++) {
            pose[i] = Mth.lerp(t, from.pose[i], to.pose[i]);
        }
        System.arraycopy(pose, 0, out, 0, SIZE);
        if (pose[AIR] > 0) {
            float[] flight = flight(ticks * BEATS, pose[EFFORT], pose[SPEED], 0);
            for (int i = 0; i < SIZE; i++) {
                out[i] += pose[AIR] * flight[i];
            }
        }
        if (pose[RUNS] > 0) {
            walk(out, ticks * STEPS, pose[RUNS]);
        }
    }

    /** It never stops to think. */
    @Override
    public void thought(BeastThought thought, float ticks, float length, float[] out) {
        Arrays.fill(out, 0);
    }

    @Override
    public void death(float ticks, float[] out) {
        at(DEATH, ticks, out);
    }

    @Override
    public int deathTicks() {
        return DEATH_TICKS;
    }

    @Override
    public void look(float yaw, float pitch, float amount, float[] out) {
        out[LOOK] -= yaw * amount;
        out[HEAD] += pitch * 0.6f * amount;
    }

    /**
     * Replaces a pose by the one of its flight.
     *
     * @param amount from 0, on the ground, to 1
     * @param beats  how far its wing beats are: one for each turn of 2 pi
     * @param effort of its beats: 0 to glide, 1 to climb or to stay in place
     * @param speed  from 0, hovering upright, to 1, lying flat
     * @param bank   degrees that it leans to its left
     */
    public static void fly(float amount, float beats, float effort, float speed, float bank, float[] out) {
        float[] flight = flight(beats, effort, speed, bank);
        for (int i = 0; i < SIZE; i++) {
            out[i] = Mth.lerp(amount, out[i], flight[i]);
        }
    }

    private static float[] flight(float beats, float effort, float speed, float bank) {
        float[] pose = new float[SIZE];
        // The wings go down fast and up slowly. Their tips come after them.
        float beat = Mth.sin(beats + 0.45f * Mth.sin(beats)), rises = Mth.cos(beats);
        pose[DOWN] = 5 * effort * beat;
        pose[PITCH] = Mth.lerp(speed, -34, -2) - 3 * effort * rises;
        pose[NECK] = Mth.lerp(speed, 26, 22) + 3 * effort * rises;
        pose[HEAD] = Mth.lerp(speed, 14, -18);
        pose[TAIL] = Mth.lerp(speed, 1.5f, 1) - 2 * effort * beat;
        pose[HELD] = 1;
        pose[ROLL] = bank;
        pose[SIDE] = bank * 0.2f;
        for (int leg : new int[] {RIGHT_LEG, LEFT_LEG}) {
            pose[leg + STEP] = Mth.lerp(speed, -5, -21) + (leg == LEFT_LEG ? 2 : 0);
            pose[leg + LIFT] = Mth.lerp(speed, 9, 13) + 2 * effort * beat;
            pose[leg + PAW] = Mth.lerp(speed, 32, 74);
        }
        for (int wing : new int[] {RIGHT_WING, LEFT_WING}) {
            pose[wing + OPEN] = 1;
            pose[wing + RAISE] = 9 + 3 * beat * (1 - effort) + (4 + 40 * beat) * effort;
            pose[wing + FLEX] = 4 - (4 + 24 * effort) * rises;
            pose[wing + SWING] = Mth.lerp(speed, 4, -6) - 14 * effort * Math.max(0, rises);
            pose[wing + TWIST] = -10 * effort * rises;
        }
        return pose;
    }

    /** Adds what its charge shows: the organs of the neck come out from 0 to 1. */
    public static void charge(float organs, float[] out) {
        out[ORGANS] = Math.max(out[ORGANS], organs);
    }

    /**
     * Adds its steps to a pose. One hand, then the leg of the other side.
     *
     * @param step   how far it went: two steps for each turn of 2 pi
     * @param amount from 0, standing still, to 1, running
     */
    public static void walk(float[] pose, float step, float amount) {
        float run = Mth.clamp((amount - 0.6f) / 0.4f, 0, 1), there = Math.min(1, amount * 3);
        foot(pose, RIGHT_WING, step, Mth.lerp(run, 9, 15) * there, Mth.lerp(run, 5, 10) * there);
        foot(pose, LEFT_WING, step + Mth.lerp(run, Mth.PI, 1), Mth.lerp(run, 9, 15) * there, Mth.lerp(run, 5, 10) * there);
        foot(pose, RIGHT_LEG, step + Mth.PI - 0.5f, Mth.lerp(run, 8, 14) * there, Mth.lerp(run, 5, 8) * there);
        foot(pose, LEFT_LEG, step + Mth.lerp(run, 0, Mth.PI + 1) - 0.5f, Mth.lerp(run, 8, 14) * there, Mth.lerp(run, 5, 8) * there);
        for (int leg : new int[] {RIGHT_LEG, LEFT_LEG}) {
            pose[leg + PAW] += pose[leg + LIFT] * 4;
        }
        float bound = Mth.sin(step + 0.3f);
        pose[DOWN] += (2 + Mth.lerp(run, 0.8f * Mth.cos(step * 2), 2 * Mth.cos(step))) * there;
        pose[PITCH] += 4 * bound * run;
        pose[SPINE] += 3 * bound * run;
        pose[NECK] += Mth.lerp(run, 1.5f * Mth.cos(step * 2), -4 * bound) * there;
        pose[SIDE] += 4 * Mth.cos(step) * there * (1 - run);
        pose[ROLL] += 1.5f * Mth.sin(step) * there * (1 - run);
        pose[WAG] += 3 * Mth.sin(step) * there * (1 - run);
        pose[TAIL] += 2 * run;
    }

    private static void foot(float[] pose, int limb, float step, float stride, float lift) {
        pose[limb + STEP] += stride * Mth.cos(step);
        pose[limb + LIFT] += lift * Math.max(0, -Mth.sin(step));
    }

    // The bones

    private static final String[] NECKS = {"neck_0", "neck_1"}, WEBS = {"_web_upper", "_web_fore"};
    private static final int TAILS = 7, FANS = 5;
    /** Degrees between two strips of an open wing. */
    private static final float FAN = 17;
    /** Pixels of the blade, and how low the hand and the tip of an open wing go. */
    private static final float BLADE = 60, HAND_LOW = 18.7f, BLADE_LOW = 21.5f;

    /** One bone in the body: where it is, and how it is turned. */
    private record Frame(Vector3f at, Quaternionf turn) {
        /** The bone that hangs on this one, turned by some more degrees. */
        Frame then(Bone bone, float x, float y) {
            return new Frame(turn.transform(new Vector3f(bone.at())).add(at),
                    new Quaternionf(turn).mul(turned(bone.turn().x + x * Mth.DEG_TO_RAD, bone.turn().y + y * Mth.DEG_TO_RAD, bone.turn().z)));
        }

        Vector3f place(Vector3f point) {
            return turn.transform(new Vector3f(point)).add(at);
        }
    }

    private static Quaternionf turned(float x, float y, float z) {
        return new Quaternionf().rotationZYX(z, y, x);
    }

    /** The bones as the script made them. Only read once a pose is shown: {@link BeastSpecies} says why. */
    private static final class Rest {
        private static final Map<String, Bone> BONES = BeastSkeleton.Shape.read(Wyverncraft.id("galevolt")).bones();
        static final Bone PELVIS = of("pelvis"), SPINE = of("spine_1"), CHEST = of("chest");
        static final Frame BODY = new Frame(new Vector3f(), new Quaternionf()).then(PELVIS, 0, 0).then(SPINE, 0, 0).then(CHEST, 0, 0);
        static final Wing RIGHT = Wing.read("right", -1), LEFT = Wing.read("left", 1);
        static final Leg LEG = Leg.read();

        static Bone of(String name) {
            return Objects.requireNonNull(BONES.get(name), name);
        }
    }

    /** One wing. The directions are those of its bones at rest: where each one goes, and where its membrane is. */
    private record Wing(String name, int side, Bone shoulder, Bone elbow, Bone wrist, Bone knuckle, float upper, float fore, Vector3f handAtRest, Vector3f pole, Quaternionf knuckleAtRest,
                        Vector3f upperBack, Vector3f foreBack, Vector3f hand, Vector3f handBack) {
        static Wing read(String name, int side) {
            Bone shoulder = Rest.of(name + "_shoulder"), elbow = Rest.of(name + "_elbow"), wrist = Rest.of(name + "_wrist"), knuckle = Rest.of(name + "_knuckle");
            Frame arm = Rest.BODY.then(shoulder, 0, 0), forearm = arm.then(elbow, 0, 0), hand = forearm.then(wrist, 0, 0);
            Vector3f way = new Vector3f(hand.at).sub(arm.at).normalize(), pole = new Vector3f(forearm.at).sub(arm.at);
            return new Wing(name, side, shoulder, elbow, wrist, knuckle, elbow.at().length(), wrist.at().length(), hand.at, across(pole, way), hand.then(knuckle, 0, 0).turn,
                    back(arm.turn), back(forearm.turn), hand.turn.transform(new Vector3f(side, 0, 0)), back(hand.turn));
        }

        private static Vector3f back(Quaternionf turn) {
            return turn.transform(new Vector3f(0, 0, 1));
        }
    }

    /** What is left of a direction without its share along another one. */
    private static Vector3f across(Vector3f direction, Vector3f along) {
        return direction.sub(new Vector3f(along).mul(direction.dot(along))).normalize();
    }

    @Override
    public void apply(float[] pose, float turned, Bones bones) {
        float roll = pose[ROLL] * Mth.DEG_TO_RAD;
        bones.turn(ROOT, 0, -turned, pose[ROLL]);
        // Around the middle of its body, whichever way it faces.
        float aside = MIDDLE * Mth.sin(roll);
        bones.move(ROOT, aside, pose[SINK] + MIDDLE * (1 - Mth.cos(roll)), 0);
        float side = pose[SIDE] * -0.33f;
        bones.move("pelvis", 0, pose[DOWN], 0);
        bones.turn("pelvis", pose[PITCH], 0, 0);
        bones.turn("spine_1", pose[SPINE], side, 0);
        bones.turn("chest", pose[SPINE], side * 1.4f, 0);
        Frame hips = new Frame(new Vector3f(0, pose[DOWN], 0), new Quaternionf()).then(Rest.PELVIS, pose[PITCH], 0),
                chest = hips.then(Rest.SPINE, pose[SPINE], side).then(Rest.CHEST, pose[SPINE], side * 1.4f);
        for (String neck : NECKS) {
            bones.turn(neck, pose[NECK] * 0.5f, pose[LOOK] * -0.25f, 0);
        }
        bones.turn("head", pose[HEAD], pose[LOOK] * -0.35f, pose[LEAN]);
        bones.turn("jaw", pose[JAW], 0, 0);
        for (int i = 0; i < TAILS; i++) {
            // It does not follow the hips when it rears.
            bones.turn("tail_" + i, pose[TAIL] - (i < 2 ? pose[PITCH] * 0.35f : 0), pose[WAG], 0);
        }
        wing(Rest.RIGHT, chest, pose, RIGHT_WING, bones);
        wing(Rest.LEFT, chest, pose, LEFT_WING, bones);
        leg("right", -1, hips, pose, RIGHT_LEG, bones);
        leg("left", 1, hips, pose, LEFT_LEG, bones);
        charged("right", -1, pose, bones);
        charged("left", 1, pose, bones);
    }

    private static void charged(String name, int side, float[] pose, Bones bones) {
        float fold = pose[HORNS], out = pose[ORGANS];
        bones.turn("horn_" + name, 6 * fold, side * 74 * fold, side * 10 * fold);
        bones.turn("horn_" + name + "_end", 0, side * 17 * fold, 0);
        bones.turn("mandible_" + name, 0, side * pose[JAW] * -0.5f, 0);
        // First out of its slot, then open like a fin.
        bones.move("organ_" + name, side * 3.4f * Math.min(1, out * 2), -1.5f * out, 0);
        bones.turn("organ_" + name, 26 * out, side * 52 * out, 0);
        bones.turn("organ_" + name + "_fin", 12 * out, side * 16 * out, 0);
        bones.turn("organ_" + name + "_end", 8 * out, side * -26 * out, 0);
    }

    /** Folded, it bends so that its hand is where the pose wants it. Open, it is pointed from the chest. */
    private static void wing(Wing wing, Frame chest, float[] pose, int channel, Bones bones) {
        int side = wing.side;
        float open = Mth.clamp(pose[channel + OPEN], 0, 1), raise = pose[channel + RAISE], swing = pose[channel + SWING];
        Frame arm = chest.then(wing.shoulder, 0, 0);
        // Standing.
        Vector3f hand = Rest.BODY.turn.transformInverse(new Vector3f(wing.handAtRest).sub(Rest.BODY.at));
        hand = onGround(new Vector3f(wing.handAtRest), pose).lerp(chest.place(hand), pose[HELD]).add(side * pose[channel + APART], -pose[channel + LIFT], -pose[channel + STEP]);
        Vector3f way = hand.sub(arm.at);
        float far = Mth.clamp(way.length(), Math.abs(wing.upper - wing.fore) + 2, wing.upper + wing.fore - 0.05f);
        way.normalize();
        float along = (wing.upper * wing.upper + far * far - wing.fore * wing.fore) / (2 * far);
        Vector3f bend = across(new Vector3f(wing.pole), way).mul(Mth.sqrt(Math.max(0, wing.upper * wing.upper - along * along)));
        Vector3f upper = new Vector3f(way).mul(along).add(bend), fore = new Vector3f(way).mul(far).sub(upper);
        // Open. The arm goes less far than the hand.
        float twist = pose[channel + TWIST];
        float armBack = 4 - 0.5f * swing, foreBack = -4 - 0.75f * swing, handBack = 22 - swing;
        upper = blend(upper, wing.upper, aim(chest, side, armBack, 0.8f * raise), open);
        fore = blend(fore, wing.fore, aim(chest, side, foreBack, raise), open);
        hand = blend(wing.hand, 1, aim(chest, side, handBack, 0.9f * raise + pose[channel + FLEX]), open);
        // The membranes are behind, level with the body.
        Vector3f armWeb = blend(wing.upperBack, 1, aim(chest, side, armBack + 90, twist), open), foreWeb = blend(wing.foreBack, 1, aim(chest, side, foreBack + 90, twist), open),
                handWeb = blend(wing.handBack, 1, aim(chest, side, handBack + 90, twist), open);
        if (pose[HELD] == 0) {
            // An open wing lies on the ground rather than going through it.
            float elbow = above(upper, arm.at.y, wing.upper, HAND_LOW), wrist = above(fore, elbow, wing.fore, HAND_LOW), tip = above(hand, wrist, BLADE, BLADE_LOW);
            flatten(armWeb, upper, elbow * open);
            flatten(foreWeb, fore, wrist * open);
            flatten(handWeb, hand, tip * open);
        }
        Quaternionf arms = frame(side, upper, armWeb), forearm = frame(side, fore, foreWeb), palm = frame(side, hand, handWeb),
                knuckle = new Quaternionf(wing.knuckleAtRest).slerp(palm, open);
        turn(wing.name + "_shoulder", wing.shoulder, chest.turn, arms, bones);
        turn(wing.name + "_elbow", wing.elbow, arms, forearm, bones);
        turn(wing.name + "_wrist", wing.wrist, forearm, palm, bones);
        turn(wing.name + "_knuckle", wing.knuckle, palm, knuckle, bones);
        // The membranes of the arm stay folded while the wing leaves its side.
        float unfolded = Mth.clamp((open - 0.4f) / 0.4f, 0, 1);
        for (String web : WEBS) {
            bones.turn(wing.name + web + "_mid", -172 * unfolded, 0, 0);
            bones.turn(wing.name + web + "_end", 172 * unfolded, 0, 0);
        }
        for (int i = 0; i < FANS; i++) {
            bones.move(wing.name + "_fan_" + i, -side * (6 + i) * open, 0, 0);
            bones.turn(wing.name + "_fan_" + i, 0, -side * FAN * i * open, 0);
        }
    }

    /** Where a place on the ground is for a body that leans. */
    private static Vector3f onGround(Vector3f place, float[] pose) {
        return place.sub(0, MIDDLE, 0).rotateZ(-pose[ROLL] * Mth.DEG_TO_RAD).add(0, MIDDLE - pose[SINK] * (1 - pose[HELD]), 0);
    }

    /**
     * Points a bone higher if its end would be too low.
     *
     * @param from   how low it begins
     * @param lowest how low its end can be
     * @return how low it ends
     */
    private static float above(Vector3f direction, float from, float length, float lowest) {
        float most = Mth.clamp((lowest - from) / length, -0.95f, 0.95f);
        if (direction.y > most) {
            float flat = Mth.sqrt((1 - most * most) / Math.max(1e-4f, direction.x * direction.x + direction.z * direction.z));
            direction.set(direction.x * flat, most, direction.z * flat);
        }
        return from + direction.y * length;
    }

    /** Lays a membrane down, once its bone is low enough. */
    private static void flatten(Vector3f web, Vector3f along, float low) {
        across(web, along);
        if (web.y > 0) {
            web.y *= 1 - Mth.clamp((low - 2) / 10, 0, 1);
        }
    }

    /** A direction from the chest, in degrees backwards and up. */
    private static Vector3f aim(Frame chest, int side, float back, float up) {
        float flat = Mth.cos(up * Mth.DEG_TO_RAD);
        return chest.turn.transform(new Vector3f(side * flat * Mth.cos(back * Mth.DEG_TO_RAD), -Mth.sin(up * Mth.DEG_TO_RAD), flat * Mth.sin(back * Mth.DEG_TO_RAD)));
    }

    private static Vector3f blend(Vector3f folded, float length, Vector3f open, float amount) {
        return new Vector3f(folded).div(length).lerp(open, amount).normalize();
    }

    /** Turned so that x goes along the bone, outwards, and z towards the back of its membrane. */
    private static Quaternionf frame(int side, Vector3f along, Vector3f back) {
        Vector3f z = across(new Vector3f(back), along), x = new Vector3f(along).mul(side);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, new Vector3f(z).cross(x), z));
    }

    /** Asks for the turn that brings a bone there. */
    private static void turn(String name, Bone rest, Quaternionf parent, Quaternionf wanted, Bones bones) {
        // Through a matrix: this version of JOML gives a wrong first angle for a quaternion.
        Vector3f angles = new Matrix3f().rotation(new Quaternionf(parent).conjugate().mul(wanted)).getEulerAnglesZYX(new Vector3f()).sub(rest.turn());
        bones.turn(name, angles.x * Mth.RAD_TO_DEG, angles.y * Mth.RAD_TO_DEG, angles.z * Mth.RAD_TO_DEG);
    }

    /** One hind leg, seen from the side: pixels down and backwards, degrees that each bone nods in the body. Both are the same. */
    private record Leg(Bone hip, float thigh, float shin, float sole, float thighTurn, float shinTurn, float ankleTurn, float hipY, float hipZ, float ankleY, float ankleZ) {
        static Leg read() {
            Bone hip = Rest.of("right_hip"), knee = Rest.of("right_knee"), ankle = Rest.of("right_ankle"), foot = Rest.of("right_foot");
            float body = Rest.PELVIS.turn().x, thigh = body + hip.turn().x, shin = thigh + knee.turn().x, last = shin + ankle.turn().x;
            Vector3f top = new Frame(new Vector3f(), new Quaternionf()).then(Rest.PELVIS, 0, 0).place(hip.at());
            return new Leg(hip, knee.at().y, ankle.at().y, foot.at().y, thigh, shin, last, top.y, top.z, top.y + knee.at().y * Mth.cos(thigh) + ankle.at().y * Mth.cos(shin),
                    top.z + knee.at().y * Mth.sin(thigh) + ankle.at().y * Mth.sin(shin));
        }
    }

    /** Bends one leg so that its foot is where the pose wants it, or as close as it can. */
    private static void leg(String name, int side, Frame hips, float[] pose, int channel, Bones bones) {
        Leg leg = Rest.LEG;
        Vector3f top = hips.place(leg.hip.at());
        float held = pose[HELD], out = pose[channel + OUT], last = leg.ankleTurn + pose[channel + PAW] * Mth.DEG_TO_RAD;
        float under = onGround(new Vector3f(leg.hip.at().x * -side, leg.ankleY, 0), pose).y;
        // The last bone keeps its own direction: the two others have to bring it there.
        float y = Mth.lerp(held, under, leg.ankleY - leg.hipY + top.y) - pose[channel + LIFT] - top.y + leg.sole * (Mth.cos(leg.ankleTurn) - Mth.cos(last)),
                z = Mth.lerp(held, leg.ankleZ, leg.ankleZ - leg.hipZ + top.z) - pose[channel + STEP] - top.z + leg.sole * (Mth.sin(leg.ankleTurn) - Mth.sin(last));
        float far = Mth.clamp(Mth.sqrt(y * y + z * z), Math.abs(leg.thigh - leg.shin) + 4, leg.thigh + leg.shin - 0.05f), way = (float) Mth.atan2(z, y);
        float thigh = way - (float) Math.acos(Mth.clamp((leg.thigh * leg.thigh + far * far - leg.shin * leg.shin) / (2 * leg.thigh * far), -1, 1));
        float shin = (float) Mth.atan2(far * Mth.sin(way) - leg.thigh * Mth.sin(thigh), far * Mth.cos(way) - leg.thigh * Mth.cos(thigh));
        float body = Rest.PELVIS.turn().x + pose[PITCH] * Mth.DEG_TO_RAD;
        bones.turn(name + "_hip", Mth.wrapDegrees((thigh - body - leg.thighTurn + Rest.PELVIS.turn().x) * Mth.RAD_TO_DEG), 0, -side * out);
        bones.turn(name + "_knee", Mth.wrapDegrees((shin - thigh - leg.shinTurn + leg.thighTurn) * Mth.RAD_TO_DEG), 0, 0);
        bones.turn(name + "_ankle", Mth.wrapDegrees((last - shin - leg.ankleTurn + leg.shinTurn) * Mth.RAD_TO_DEG), 0, side * out * 0.6f);
    }
}
