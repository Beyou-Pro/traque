package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSkeleton.Bone;
import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.BloodClawMove;
import net.minecraft.util.Mth;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/**
 * How the BloodClaw holds itself. They follow the ticks of {@link BloodClawMove}. The model shows them and {@link BeastSkeleton} places what
 * can be hit from the same numbers.
 *
 * <p>A pose moves the body and says where each paw is. The legs bend by themselves to reach it, so that the paws stay on the ground.
 */
public final class BloodClawPoses implements BeastPoses<BloodClawMove, BeastThought> {
    public static final BloodClawPoses POSES = new BloodClawPoses();

    /**
     * Pixels the body goes down. Degrees its front goes down, around its hips. The back nods, then turns to the left. The neck and the head nod
     * down, look to the left together, the head leans to its left, the jaw opens. The tail goes up, then to the left.
     */
    public static final int DOWN = 0, PITCH = 1, SPINE = 2, SIDE = 3, NECK = 4, HEAD = 5, LOOK = 6, LEAN = 7, JAW = 8, TAIL = 9, WAG = 10;
    /** From 0, folded, to 1, out: the claws in front, then behind. */
    public static final int CLAWS = 11, HIND_CLAWS = 12;
    /** From 0 to 1: the forelegs hang from the shoulders instead of standing on the ground. */
    public static final int HELD = 13;
    /** The whole beast rolls on its left side, and its front goes up along a wall. */
    public static final int ROLL = 14, CLIMB = 15;
    /** Four numbers for each leg: pixels its paw goes forward and up, degrees its toes go down, and degrees the leg opens outwards. */
    public static final int RIGHT = 16, LEFT = 20, RIGHT_HIND = 24, LEFT_HIND = 28, SIZE = 32;
    public static final int STEP = 0, LIFT = 1, PAW = 2, OUT = 3;

    private static final String[] SPINES = {"pelvis", "spine_2", "spine_1", "spine_0"}, NECKS = {"neck_0", "neck_1", "neck_2"};
    private static final int TAILS = 7, CLAWS_OF_A_PAW = 6;
    /** Pixels between the middle of the body and the ground once it lies there. */
    private static final float LYING = 9;
    private static final float GROUND = 24;

    // The poses

    private record Key(float tick, float[] pose) {}

    /** @param channels each one followed by its value: the others are 0 */
    private static Key key(float tick, float... channels) {
        float[] pose = new float[SIZE];
        for (int i = 0; i < channels.length; i += 2) {
            pose[(int) channels[i]] = channels[i + 1];
        }
        return new Key(tick, pose);
    }

    /** The same pose with some channels changed. */
    private static Key and(float tick, Key like, float... channels) {
        float[] pose = like.pose.clone();
        for (int i = 0; i < channels.length; i += 2) {
            pose[(int) channels[i]] = channels[i + 1];
        }
        return new Key(tick, pose);
    }

    private static final Key STILL = key(0);

    /** The right paw is behind and high, ready to strike. */
    private static Key armed(float tick) {
        return key(tick, DOWN, 3, PITCH, -2, SPINE, 1, SIDE, -9, NECK, -3, HEAD, -4, JAW, 16, TAIL, 2, WAG, 5, CLAWS, 1,
                RIGHT + STEP, 1, RIGHT + LIFT, 15, RIGHT + PAW, -35, RIGHT + OUT, 24, LEFT + STEP, 3, RIGHT_HIND + STEP, -3, LEFT_HIND + STEP, 2);
    }

    private static Key struck(float tick) {
        return key(tick, DOWN, 5, PITCH, 4, SPINE, 1, SIDE, 9, NECK, -4, HEAD, -4, JAW, 24, TAIL, 4, WAG, -6, CLAWS, 1,
                RIGHT + STEP, 15, RIGHT + LIFT, 5, RIGHT + PAW, 14, RIGHT + OUT, -16, LEFT + STEP, -3, RIGHT_HIND + STEP, 3, LEFT_HIND + STEP, -3);
    }

    /** The same on the other side. */
    private static Key mirrored(Key key) {
        float[] pose = key.pose.clone();
        for (int channel : new int[] {SIDE, LOOK, LEAN, WAG}) {
            pose[channel] *= -1;
        }
        for (int i = 0; i < 4; i++) {
            pose[RIGHT + i] = key.pose[LEFT + i];
            pose[LEFT + i] = key.pose[RIGHT + i];
            pose[RIGHT_HIND + i] = key.pose[LEFT_HIND + i];
            pose[LEFT_HIND + i] = key.pose[RIGHT_HIND + i];
        }
        return new Key(key.tick, pose);
    }

    private static final Key[] SLASH = {STILL, armed(7), struck(11), mirrored(armed(13)), mirrored(struck(16)), and(19, mirrored(struck(16)), LEFT + LIFT, 0),
            key(28)};

    private static Key crouched(float tick) {
        return key(tick, DOWN, 6, PITCH, 7, SPINE, 1, NECK, 7, HEAD, -17, JAW, 34, TAIL, 5, RIGHT + STEP, 5, LEFT + STEP, 3, RIGHT_HIND + STEP, 5, LEFT_HIND + STEP, 7);
    }

    /** Stretched in the middle of its rush, its jaws open. */
    private static Key rushing(float tick) {
        return key(tick, DOWN, 4, PITCH, 1, SPINE, -1, NECK, -3, HEAD, -13, JAW, 42, TAIL, 4, RIGHT + STEP, 15, RIGHT + LIFT, 3, LEFT + STEP, 12, LEFT + LIFT, 5,
                RIGHT_HIND + STEP, -13, RIGHT_HIND + PAW, 20, LEFT_HIND + STEP, -11, LEFT_HIND + PAW, 20);
    }

    private static Key snapped(float tick) {
        return key(tick, DOWN, 5, PITCH, 3, NECK, 3, HEAD, -4, JAW, -5, TAIL, 9, RIGHT + STEP, 9, LEFT + STEP, 6, RIGHT_HIND + STEP, 8, LEFT_HIND + STEP, 6);
    }

    private static final Key[] BITE = {STILL, crouched(9), rushing(13), rushing(16), snapped(18), and(24, snapped(18), DOWN, 4, JAW, 6), key(34)};

    private static final Key[] FEINT = {STILL,
            key(5, DOWN, 7, PITCH, 1, NECK, 2, HEAD, -6, JAW, 8, RIGHT + STEP, 5, LEFT + STEP, 5, RIGHT_HIND + STEP, -3, LEFT_HIND + STEP, -3),
            key(9, DOWN, -1, PITCH, -8, NECK, 5, HEAD, 4, JAW, 10, TAIL, 6, RIGHT + STEP, 9, RIGHT + LIFT, 5, LEFT + STEP, 7, LEFT + LIFT, 7,
                    RIGHT_HIND + STEP, 6, RIGHT_HIND + LIFT, 4, LEFT_HIND + STEP, 8, LEFT_HIND + LIFT, 3),
            crouched(14), rushing(18), rushing(21), snapped(24), key(38)};

    private static final Key[] POUNCE = {STILL,
            key(9, DOWN, 11, PITCH, 1, NECK, -3, HEAD, -8, JAW, 10, TAIL, 12, CLAWS, 1, HIND_CLAWS, 0.4f, RIGHT + STEP, 6, LEFT + STEP, 6, RIGHT_HIND + STEP, 5, LEFT_HIND + STEP, 5),
            key(12, DOWN, 11, PITCH, -2, NECK, -4, HEAD, -8, JAW, 18, TAIL, 13, CLAWS, 1, HIND_CLAWS, 0.4f, RIGHT + STEP, 7, LEFT + STEP, 7, RIGHT_HIND + STEP, 5, LEFT_HIND + STEP, 5),
            key(16, DOWN, 0, PITCH, -20, NECK, 8, HEAD, 6, JAW, 34, TAIL, -4, CLAWS, 1, HELD, 1, RIGHT + STEP, 18, RIGHT + LIFT, 9, RIGHT + PAW, -30, RIGHT + OUT, 10,
                    LEFT + STEP, 18, LEFT + LIFT, 9, LEFT + PAW, -30, LEFT + OUT, 10,
                    RIGHT_HIND + STEP, -14, RIGHT_HIND + LIFT, 4, RIGHT_HIND + PAW, 45, LEFT_HIND + STEP, -13, LEFT_HIND + LIFT, 4, LEFT_HIND + PAW, 45),
            key(22, DOWN, 0, PITCH, 8, NECK, -6, HEAD, -8, JAW, 40, TAIL, 5, CLAWS, 1, HELD, 1, RIGHT + STEP, 17, RIGHT + LIFT, 5, RIGHT + PAW, 5, LEFT + STEP, 17, LEFT + LIFT, 5, LEFT + PAW, 5,
                    RIGHT_HIND + STEP, 3, RIGHT_HIND + LIFT, 9, LEFT_HIND + STEP, 1, LEFT_HIND + LIFT, 8),
            key(26, DOWN, 9, PITCH, 5, NECK, -4, HEAD, -10, JAW, 26, TAIL, 9, CLAWS, 1, RIGHT + STEP, 10, RIGHT + OUT, 6, LEFT + STEP, 9, LEFT + OUT, 6, RIGHT_HIND + STEP, 7, LEFT_HIND + STEP, 6),
            key(32, DOWN, 6, PITCH, 2, NECK, 2, HEAD, -6, JAW, 12, TAIL, 3, CLAWS, 0.6f, RIGHT + STEP, 6, LEFT + STEP, 5, RIGHT_HIND + STEP, 3, LEFT_HIND + STEP, 3),
            key(42)};

    /** Along the wall, its claws in it, and its head turned back. */
    private static Key clinging(float tick, float look) {
        return key(tick, DOWN, 9, SPINE, -2, NECK, -9, HEAD, -8, LOOK, look, JAW, 20, TAIL, 14, WAG, look / 9, CLAWS, 1, HIND_CLAWS, 1, CLIMB, 82,
                RIGHT + STEP, 6, RIGHT + OUT, 14, LEFT + STEP, 1, LEFT + OUT, 14, RIGHT_HIND + STEP, 2, RIGHT_HIND + OUT, 10, LEFT_HIND + STEP, 7, LEFT_HIND + OUT, 10);
    }

    private static final Key[] RICOCHET = {STILL,
            key(2, DOWN, 9, PITCH, -6, NECK, -4, HEAD, -6, JAW, 8, TAIL, 4, CLAWS, 0.6f, HIND_CLAWS, 0.6f, RIGHT + STEP, 4, LEFT + STEP, 6),
            key(5, DOWN, 1, CLIMB, 48, NECK, -6, HEAD, 0, JAW, 14, CLAWS, 1, HIND_CLAWS, 1, RIGHT + STEP, 10, RIGHT + OUT, 12, LEFT + STEP, 8, LEFT + OUT, 12,
                    RIGHT_HIND + STEP, -9, LEFT_HIND + STEP, -7),
            clinging(8, 0), clinging(13, 55), clinging(22, 74), clinging(31, 58), clinging(38, 72), and(43, clinging(43, 72), DOWN, 12, JAW, 34, TAIL, 20),
            clinging(46, 70),
            key(49, DOWN, 0, CLIMB, 12, PITCH, -4, NECK, -6, HEAD, -8, JAW, 40, TAIL, 2, CLAWS, 1, HELD, 1, RIGHT + STEP, 19, RIGHT + LIFT, 8, RIGHT + PAW, -25, RIGHT + OUT, 14,
                    LEFT + STEP, 19, LEFT + LIFT, 8, LEFT + PAW, -25, LEFT + OUT, 14,
                    RIGHT_HIND + STEP, -13, RIGHT_HIND + LIFT, 5, RIGHT_HIND + PAW, 45, LEFT_HIND + STEP, -14, LEFT_HIND + LIFT, 5, LEFT_HIND + PAW, 45),
            key(53, DOWN, 1, PITCH, 14, NECK, -10, HEAD, -10, JAW, 42, TAIL, 6, CLAWS, 1, HELD, 1, RIGHT + STEP, 18, RIGHT + LIFT, 5, LEFT + STEP, 18, LEFT + LIFT, 5,
                    RIGHT_HIND + STEP, -5, RIGHT_HIND + LIFT, 11, LEFT_HIND + STEP, -7, LEFT_HIND + LIFT, 10),
            key(56, DOWN, 11, PITCH, 7, NECK, -5, HEAD, -10, JAW, 24, TAIL, 12, CLAWS, 1, RIGHT + STEP, 11, RIGHT + OUT, 8, LEFT + STEP, 10, LEFT + OUT, 8, RIGHT_HIND + STEP, 7, LEFT_HIND + STEP, 6),
            key(68, DOWN, 9, PITCH, 4, NECK, 4, HEAD, -6, JAW, 14, TAIL, 3, CLAWS, 0.8f, RIGHT + STEP, 8, LEFT + STEP, 7, RIGHT_HIND + STEP, 4, LEFT_HIND + STEP, 3),
            key(80)};

    /** Its hips turn and its tail is on the other side. */
    private static final Key[] SWEEP = {STILL,
            key(9, DOWN, 6, PITCH, 1, SIDE, 14, LOOK, 38, NECK, 2, HEAD, -5, JAW, 12, TAIL, -1, WAG, 13, RIGHT + STEP, 5, LEFT + STEP, -2, RIGHT_HIND + STEP, -3, LEFT_HIND + STEP, 5),
            key(12, DOWN, 7, PITCH, -2, SIDE, -8, LOOK, -20, NECK, 0, HEAD, -4, JAW, 24, TAIL, -2.2f, WAG, -4, RIGHT + STEP, 7, RIGHT + OUT, 8, LEFT + STEP, 6, LEFT + OUT, 8, RIGHT_HIND + OUT, 6, LEFT_HIND + OUT, 6),
            key(18, DOWN, 7, PITCH, -2, SIDE, -10, LOOK, -24, NECK, 0, HEAD, -4, JAW, 24, TAIL, -2.2f, WAG, -7, RIGHT + STEP, 6, RIGHT + OUT, 8, LEFT + STEP, 7, LEFT + OUT, 8, RIGHT_HIND + OUT, 6, LEFT_HIND + OUT, 6),
            key(24, DOWN, 6, PITCH, 1, SIDE, -5, LOOK, -10, NECK, 3, HEAD, -5, JAW, 10, TAIL, -1, WAG, -9, RIGHT + STEP, 3, LEFT + STEP, 2),
            key(38)};

    /** On its hind legs. */
    private static Key reared(float tick, float higher) {
        return key(tick, DOWN, 3 - higher, PITCH, -46 - 4 * higher, SPINE, -1, NECK, 9, HEAD, 9, JAW, 30, TAIL, -1.5f, CLAWS, 1, HELD, 1,
                RIGHT + STEP, 14, RIGHT + LIFT, 17 + higher, RIGHT + PAW, -20, RIGHT + OUT, 12, LEFT + STEP, 13, LEFT + LIFT, 16 + higher, LEFT + PAW, -20, LEFT + OUT, 12,
                RIGHT_HIND + STEP, -5, RIGHT_HIND + OUT, 5, LEFT_HIND + STEP, -2, LEFT_HIND + OUT, 5);
    }

    private static Key stuck(float tick, float pull) {
        return key(tick, DOWN, 9 - 3 * pull, PITCH, 10 - 7 * pull, NECK, -2 + 5 * pull, HEAD, -10, JAW, 14 + 6 * pull, TAIL, 4 + 5 * pull, CLAWS, 1,
                RIGHT + STEP, 10, RIGHT + OUT, 6, LEFT + STEP, 10, LEFT + OUT, 6, RIGHT_HIND + STEP, 3, LEFT_HIND + STEP, 5);
    }

    private static final Key[] SLAM = {STILL,
            key(4, DOWN, 7, PITCH, 4, NECK, 2, HEAD, -8, JAW, 10, CLAWS, 0.8f, RIGHT_HIND + STEP, 2, LEFT_HIND + STEP, 3), reared(13, 0), reared(18, 1),
            stuck(20.5f, 0), stuck(26, 0), stuck(31, 1), stuck(35, 0), stuck(41, 1), stuck(45, 0.2f), key(54)};

    private static final Key[] FLURRY = {STILL,
            key(6, DOWN, 5, PITCH, 3, NECK, 5, HEAD, 4, JAW, 22, TAIL, 4, CLAWS, 1, RIGHT + STEP, 4, LEFT + STEP, 4), armed(14), armed(15),
            struck(18), mirrored(armed(22)), mirrored(struck(25)), armed(29), struck(32), mirrored(armed(36)), mirrored(struck(39)),
            crouched(45), rushing(48), rushing(51), snapped(53),
            key(55.5f, DOWN, 6, SIDE, 14, LOOK, 34, HEAD, -5, JAW, 12, TAIL, -1, WAG, 13, RIGHT + STEP, 5, RIGHT_HIND + STEP, -3, LEFT_HIND + STEP, 5),
            key(58, DOWN, 7, PITCH, -2, SIDE, -8, LOOK, -20, HEAD, -4, JAW, 26, TAIL, -2.2f, WAG, -4, RIGHT + STEP, 7, RIGHT + OUT, 8, LEFT + STEP, 6, LEFT + OUT, 8),
            key(64, DOWN, 7, PITCH, -2, SIDE, -10, LOOK, -24, HEAD, -4, JAW, 26, TAIL, -2.2f, WAG, -7, RIGHT + STEP, 6, RIGHT + OUT, 8, LEFT + STEP, 7, LEFT + OUT, 8),
            panting(74, 1), panting(80, 0), panting(86, 1), panting(92, 0), panting(98, 1), key(106)};

    private static Key panting(float tick, float breath) {
        return key(tick, DOWN, 7 + breath, PITCH, 4 + breath, NECK, 7 + 3 * breath, HEAD, -4, JAW, 16 + 8 * breath, TAIL, -4, RIGHT + STEP, 4, LEFT + STEP, 2,
                RIGHT + OUT, 5, LEFT + OUT, 5);
    }

    private static final Key[] ROAR = {STILL,
            key(7, DOWN, 5, PITCH, 6, NECK, 10, HEAD, 6, JAW, 4, TAIL, 3, RIGHT + STEP, 4, LEFT + STEP, 4),
            key(11, DOWN, 1, PITCH, -10, SPINE, -2, NECK, -12, HEAD, -16, JAW, 46, TAIL, 5, CLAWS, 0.5f, RIGHT + STEP, 7, RIGHT + OUT, 6, LEFT + STEP, 6, LEFT + OUT, 6),
            key(14, DOWN, 2, PITCH, -9, SPINE, -2, NECK, -11, HEAD, -13, LEAN, 6, JAW, 42, TAIL, 5, WAG, 3, CLAWS, 0.5f, RIGHT + STEP, 7, RIGHT + OUT, 6, LEFT + STEP, 6, LEFT + OUT, 6),
            key(18, DOWN, 2, PITCH, -9, SPINE, -2, NECK, -11, HEAD, -14, LEAN, -6, JAW, 46, TAIL, 5, WAG, -3, CLAWS, 0.5f, RIGHT + STEP, 7, RIGHT + OUT, 6, LEFT + STEP, 6, LEFT + OUT, 6),
            key(30)};

    private static final Key[] STAGGER = {STILL,
            key(5, DOWN, 3, PITCH, -8, SIDE, 9, NECK, -10, HEAD, -14, LOOK, 34, LEAN, 14, JAW, 36, TAIL, 7, WAG, 7, RIGHT + STEP, -4, LEFT + STEP, 6, LEFT + LIFT, 5),
            key(14, DOWN, 8, PITCH, 7, SIDE, -5, NECK, 8, HEAD, 0, LOOK, -20, LEAN, -10, JAW, 18, TAIL, -4, WAG, -5, RIGHT + STEP, 5, RIGHT + OUT, 10, LEFT + STEP, 2, LEFT + OUT, 8),
            key(30, DOWN, 8, PITCH, 6, NECK, 10, HEAD, 4, LOOK, 14, JAW, 14, TAIL, -4, WAG, 4, RIGHT + STEP, 4, RIGHT + OUT, 8, LEFT + STEP, 1, LEFT + OUT, 8), key(43)};

    private static final float[] SPRAWLED = {HELD, 1, RIGHT + STEP, 7, RIGHT + LIFT, 6, LEFT + STEP, 2, LEFT + LIFT, 5, RIGHT_HIND + STEP, -5, RIGHT_HIND + LIFT, 6, LEFT_HIND + STEP, 3, LEFT_HIND + LIFT, 5};

    /** It lies on its left side and struggles, then gets up. */
    private static final Key[] TOPPLE = {STILL,
            key(6, DOWN, 5, PITCH, 7, NECK, -10, HEAD, -8, JAW, 36, ROLL, 10, WAG, 5, RIGHT + LIFT, 9, RIGHT + STEP, 5),
            and(15, key(0, SPRAWLED), ROLL, 86, NECK, 5, HEAD, 6, JAW, 24, WAG, -3),
            and(26, key(0, SPRAWLED), ROLL, 82, NECK, -9, JAW, 30, WAG, 1, SIDE, 4, RIGHT + STEP, 16, LEFT + STEP, -6, RIGHT_HIND + STEP, 7, LEFT_HIND + STEP, -9),
            and(38, key(0, SPRAWLED), ROLL, 86, NECK, 4, JAW, 14, WAG, -4, RIGHT + STEP, -5, LEFT + STEP, 11, RIGHT_HIND + STEP, -10, LEFT_HIND + STEP, 8),
            and(50, key(0, SPRAWLED), ROLL, 82, NECK, -9, JAW, 28, WAG, 1, SIDE, 4, RIGHT + STEP, 14, LEFT + STEP, -5, RIGHT_HIND + STEP, 6, LEFT_HIND + STEP, -8),
            and(58, key(0, SPRAWLED), ROLL, 84, NECK, 2, JAW, 12),
            and(64, key(0, SPRAWLED), ROLL, 45, DOWN, -2, NECK, 4, JAW, 14, LEFT + LIFT, 11, LEFT_HIND + LIFT, 11),
            key(70, DOWN, 11, PITCH, 4, NECK, 8, HEAD, -4, JAW, 16, ROLL, 6, RIGHT + OUT, 8, LEFT + OUT, 8), key(81)};

    /** Its last fall. It stays on the last key. */
    private static final Key[] DEATH = {STILL,
            key(10, DOWN, 3, PITCH, -12, NECK, -16, HEAD, -16, JAW, 42, TAIL, 5, RIGHT + STEP, 5, RIGHT + LIFT, 4),
            key(22, DOWN, 11, PITCH, 7, NECK, 6, HEAD, 0, JAW, 22, TAIL, -3, ROLL, 12, RIGHT + OUT, 9, LEFT + OUT, 9),
            and(32, key(0, SPRAWLED), ROLL, 90, NECK, 8, HEAD, 6, JAW, 24, WAG, -5), and(37, key(0, SPRAWLED), ROLL, 85, NECK, 2, HEAD, 4, JAW, 20, WAG, 2),
            and(44, key(0, SPRAWLED), ROLL, 88, NECK, 8, HEAD, 8, JAW, 18, WAG, -2, SIDE, -4)};
    private static final int DEATH_TICKS = 44;
    /** When its body hits the ground. */
    static final int FALLS_AT = 32, TOPPLES_AT = 15;

    private BloodClawPoses() {}

    @Override
    public int size() {
        return SIZE;
    }

    /** @param moment in the ordinary rhythm, see {@link BloodClawMove#moment} */
    @Override
    public void move(BloodClawMove move, float moment, float[] out) {
        if (move == BloodClawMove.FEAST) {
            feast(moment, out);
            return;
        }
        at(switch (move) {
            case SLASH -> SLASH;
            case BITE -> BITE;
            case FEINT -> FEINT;
            case POUNCE -> POUNCE;
            case RICOCHET -> RICOCHET;
            case SWEEP -> SWEEP;
            case SLAM -> SLAM;
            case FLURRY -> FLURRY;
            case ROAR -> ROAR;
            case STAGGER -> STAGGER;
            case TOPPLE, FEAST -> TOPPLE;
        }, moment, out);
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

    /** Its paws hold the meat, its head tears it. */
    private static void feast(float moment, float[] out) {
        Arrays.fill(out, 0);
        float held = smooth(Math.min(moment, BloodClawMove.FEAST.ticks() - moment) / 10), pull = Mth.sin(moment * 0.45f);
        out[DOWN] = 7 * held;
        out[PITCH] = 9 * held;
        out[NECK] = (9.5f - 3 * Math.max(0, pull)) * held;
        out[HEAD] = (6 - 14 * Math.max(0, pull)) * held;
        out[LEAN] = 14 * Mth.sin(moment * 0.9f) * Math.max(0, pull) * held;
        out[JAW] = (10 + 12 * Mth.sin(moment * 1.2f)) * held;
        out[CLAWS] = held;
        out[RIGHT + STEP] = out[LEFT + STEP] = 9 * held;
        out[WAG] = 4 * Mth.sin(moment * 0.2f) * held;
    }

    /** Low, its nose close to the ground, one way then the other. */
    public static void stalk(float age, float amount, float[] pose) {
        pose[DOWN] += 3 * amount;
        pose[PITCH] += 3 * amount;
        pose[NECK] += (6 + 2 * Mth.sin(age * 0.05f)) * amount;
        pose[HEAD] += (-2 + 1.5f * Mth.sin(age * 0.9f) * Math.max(0, Mth.sin(age * 0.05f))) * amount;
        pose[LOOK] += 16 * Mth.sin(age * 0.035f) * amount;
    }

    /** Out of breath, hardly standing. */
    public static void pant(float age, float amount, float[] pose) {
        float breath = Mth.sin(age * 0.35f);
        pose[DOWN] += (4 + 0.7f * breath) * amount;
        pose[NECK] += (8 + 3 * breath) * amount;
        pose[HEAD] += -2 * amount;
        pose[JAW] += (18 + 6 * breath) * amount;
        pose[TAIL] -= 4 * amount;
        pose[SIDE] += 3 * Mth.sin(age * 0.09f) * amount;
        pose[LEAN] += 5 * Mth.sin(age * 0.09f) * amount;
    }

    // The bones

    /** The bones as the script made them, and the legs that they make. Only read once a pose is shown: {@link BeastSpecies} says why. */
    private static final class Rest {
        private static final Map<String, Bone> BONES = BeastSkeleton.Shape.read(Wyverncraft.id("bloodclaw")).bones();
        static final Leg FORE = Leg.read("right_fore", "_shoulder", "_elbow", "_wrist", 1, SPINES), HIND = Leg.read("right_hind", "_hip", "_knee", "_ankle", -1, "pelvis");

        static Bone of(String name) {
            return Objects.requireNonNull(BONES.get(name), name);
        }
    }

    /** Degrees that it nods at rest. */
    private static float bent(Bone bone) {
        return bone.turn().x * Mth.RAD_TO_DEG;
    }

    /** A place seen from the side: pixels down and backwards. The turn is that of all the bones before it. */
    private record Joint(float y, float z, float turn) {
        /** The bone that hangs on this one, turned by {@code more} degrees. */
        Joint then(Bone bone, float more) {
            float sin = Mth.sin(turn * Mth.DEG_TO_RAD), cos = Mth.cos(turn * Mth.DEG_TO_RAD);
            return new Joint(y + bone.at().y * cos - bone.at().z * sin, z + bone.at().y * sin + bone.at().z * cos, turn + bent(bone) + more);
        }
    }

    /** One leg: two long bones, then one that carries the paw. {@code knee}: 1 when the middle joint goes backwards, -1 forward. */
    private record Leg(Bone upper, Bone middle, Bone lower, Bone paw, int knee, Joint atRest, Joint pawAtRest) {
        static Leg read(String name, String upper, String middle, String lower, int knee, String... carriers) {
            Joint body = new Joint(0, 0, 0);
            for (String carrier : carriers) {
                body = body.then(Rest.of(carrier), 0);
            }
            Bone first = Rest.of(name + upper), second = Rest.of(name + middle), third = Rest.of(name + lower),
                    paw = Rest.of(name + "_foot");
            Joint top = body.then(first, 0);
            return new Leg(first, second, third, paw, knee, top, top.then(second, 0).then(third, 0).then(paw, 0));
        }
    }

    @Override
    public void apply(float[] pose, float turned, Bones bones) {
        // It rolls around the middle of its body, which goes down to the ground meanwhile.
        float roll = pose[ROLL], sunk = 1 - Mth.cos(roll * Mth.DEG_TO_RAD);
        bones.turn(ROOT, -pose[CLIMB], -turned, roll);
        bones.move(ROOT, 0, (GROUND - LYING) * sunk, 0);
        bones.move("pelvis", 0, pose[DOWN], 0);
        bones.turn("pelvis", pose[PITCH], 0, 0);
        Bone hips = Rest.of("pelvis");
        Joint pelvis = new Joint(hips.at().y + pose[DOWN], hips.at().z, bent(hips) + pose[PITCH]), shoulders = pelvis;
        for (int i = 1; i < SPINES.length; i++) {
            bones.turn(SPINES[i], pose[SPINE], pose[SIDE] * -0.33f, 0);
            shoulders = shoulders.then(Rest.of(SPINES[i]), pose[SPINE]);
        }
        for (String neck : NECKS) {
            bones.turn(neck, pose[NECK] * 0.5f, pose[LOOK] * -0.2f, 0);
        }
        bones.turn("head", pose[HEAD], pose[LOOK] * -0.4f, pose[LEAN]);
        bones.turn("jaw", pose[JAW], 0, 0);
        for (int i = 0; i < TAILS; i++) {
            // It does not follow the hips when it rears.
            bones.turn("tail_" + i, pose[TAIL] - (i < 2 ? pose[PITCH] * 0.4f : 0), pose[WAG], 0);
        }
        leg("right_fore", "_shoulder", "_elbow", "_wrist", -1, Rest.FORE, shoulders, pose, RIGHT, pose[HELD], bones);
        leg("left_fore", "_shoulder", "_elbow", "_wrist", 1, Rest.FORE, shoulders, pose, LEFT, pose[HELD], bones);
        leg("right_hind", "_hip", "_knee", "_ankle", -1, Rest.HIND, pelvis, pose, RIGHT_HIND, 0, bones);
        leg("left_hind", "_hip", "_knee", "_ankle", 1, Rest.HIND, pelvis, pose, LEFT_HIND, 0, bones);
        for (String side : new String[] {"right", "left"}) {
            claws(side + "_fore", pose[CLAWS], bones);
            claws(side + "_hind", pose[HIND_CLAWS], bones);
        }
    }

    /** Bends one leg so that its paw is where the pose wants it, or as close as it can. */
    private static void leg(String name, String upper, String middle, String lower, int side, Leg leg, Joint body, float[] pose, int channel, float held, Bones bones) {
        Joint top = body.then(leg.upper, 0);
        float step = pose[channel + STEP], lift = pose[channel + LIFT], paw = pose[channel + PAW], out = pose[channel + OUT];
        float y = Mth.lerp(held, leg.pawAtRest.y, top.y + leg.pawAtRest.y - leg.atRest.y) - lift,
                z = Mth.lerp(held, leg.pawAtRest.z, top.z + leg.pawAtRest.z - leg.atRest.z) - step;
        // The last bone keeps its own direction: the two others have to bring it there.
        float last = paw * Mth.DEG_TO_RAD, down = leg.paw.at().y;
        y -= down * Mth.cos(last) + top.y;
        z -= down * Mth.sin(last) + top.z;
        float first = leg.middle.at().y, second = leg.lower.at().y;
        float far = Mth.clamp(Mth.sqrt(y * y + z * z), Math.abs(first - second) + 1, first + second - 0.05f), way = (float) Mth.atan2(z, y);
        float bent = (float) Math.acos(Mth.clamp((first * first + far * far - second * second) / (2 * first * far), -1, 1)) * leg.knee;
        float above = way + bent;
        float below = (float) Mth.atan2(far * Mth.sin(way) - first * Mth.sin(above), far * Mth.cos(way) - first * Mth.cos(above));
        above *= Mth.RAD_TO_DEG;
        below *= Mth.RAD_TO_DEG;
        bones.turn(name + upper, above - body.turn - bent(leg.upper), 0, -side * out);
        bones.turn(name + middle, below - above - bent(leg.middle), 0, 0);
        bones.turn(name + lower, paw - below - bent(leg.lower), 0, side * out * 0.6f);
    }

    /** They turn down and slide forward, past the toes. */
    private static void claws(String limb, float out, Bones bones) {
        for (int i = 0; i < CLAWS_OF_A_PAW; i++) {
            String claw = limb + "_claw_" + i;
            bones.turn(claw, (118 + i % 3 * 7) * out, (i - 2.5f) * -5 * out, 0);
            bones.move(claw, 0, 0.8f * out, -4.2f * out);
        }
    }

    static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
