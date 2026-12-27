package dev.wyverncraft.client.beast;

import dev.wyverncraft.beast.rules.CorvalithMove;
import net.minecraft.util.Mth;

/** The moves of the Corvalith, in degrees added to its standing pose. They follow the ticks of {@link CorvalithMove}. */
final class CorvalithPoses {
    /**
     * Pixels the body goes down, the legs folding under it. Body, neck and head nod down, jaw opens. Each length of the tail
     * goes up, then to the left. The right thigh and shin swing backwards, then the left ones. The arms swing backwards.
     */
    static final int DOWN = 0, BODY = 1, NECK = 2, HEAD = 3, JAW = 4, TAIL = 5, WAG = 6, RIGHT = 7, LEFT = 9, ARMS = 11, SIZE = 12;

    private record Key(float tick, float... pose) {}

    private static final Key STILL = new Key(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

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

    private CorvalithPoses() {}

    static void at(CorvalithMove move, float ticks, float[] out) {
        Key[] keys = switch (move) {
            case KICK -> KICK;
            case SWEEP, STUMP_SWEEP -> SWEEP;
            case POUNCE -> POUNCE;
            case SHARDS -> SHARDS;
            case STAGGER -> STAGGER;
        };
        int next = 1;
        while (next < keys.length - 1 && ticks > keys[next].tick) {
            next++;
        }
        Key from = keys[next - 1], to = keys[next];
        float t = Mth.clamp((ticks - from.tick) / (to.tick - from.tick), 0, 1);
        t = t * t * (3 - 2 * t);
        for (int i = 0; i < SIZE; i++) {
            out[i] = Mth.lerp(t, from.pose[i], to.pose[i]);
        }
    }
}
