package com.example.huntaddon.beast;

import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.beast.rules.KeyFrames;
import dev.wyverncraft.beast.rules.KeyFrames.Key;

import java.util.Arrays;

/** How a Cairnhorn holds itself: the poses of each move, at the ticks of that move, and what they do to its bones. */
public final class CairnhornPoses implements BeastPoses<CairnhornMove, CairnhornThought> {
    /** Pixels the body goes down. Then degrees: head down, head to the left, tail up, legs forward and back, legs apart. */
    public static final int DOWN = 0, NOD = 1, LOOK = 2, TAIL = 3, STRIDE = 4, SPLAY = 5, SIZE = 6;

    private static final KeyFrames BUTT = new KeyFrames(new Key(0), new Key(9, 3, 35), new Key(13, 0, -40, 0, 20), new Key(30));
    private static final KeyFrames CHARGE = new KeyFrames(new Key(0), new Key(18, 4, 45, 0, 30), new Key(24, 1, 40, 0, 40, 40),
            new Key(30, 1, 40, 0, 40, -40), new Key(36, 1, 40, 0, 40, 40), new Key(60));
    private static final KeyFrames DAZED = new KeyFrames(new Key(0), new Key(8, 0, -40, 25),
            new Key(25, 5, 30, -25, -10), new Key(45, 5, 35, 20), new Key(60));
    private static final KeyFrames DEATH = new KeyFrames(new Key(0), new Key(10, 0, -45, 20, 30), new Key(24, 10, 20, 30, -10, 0, 75));

    @Override
    public int size() {
        return SIZE;
    }

    @Override
    public void move(CairnhornMove move, float ticks, float[] out) {
        (switch (move) {
            case BUTT -> BUTT;
            case CHARGE -> CHARGE;
            case DAZED -> DAZED;
        }).at(ticks, out);
    }

    @Override
    public void thought(CairnhornThought thought, float ticks, float length, float[] out) {
        Arrays.fill(out, 0);
        // A slow nod, and still again at the end.
        out[NOD] = 12 * KeyFrames.smooth(Math.min(ticks, length - ticks) / 8);
    }

    @Override
    public void death(float ticks, float[] out) {
        DEATH.at(ticks, out);
    }

    @Override
    public int deathTicks() {
        return 24;
    }

    @Override
    public void look(float yaw, float pitch, float amount, float[] out) {
        out[LOOK] -= yaw * amount;
        out[NOD] += pitch * amount;
    }

    /** The names are those of assets/huntaddon/geometry/cairnhorn.json. */
    @Override
    public void apply(float[] pose, float turned, Bones bones) {
        bones.turn(ROOT, 0, -turned, 0);
        bones.move("body", 0, pose[DOWN]);
        bones.turn("head", pose[NOD], pose[LOOK], 0);
        bones.turn("tail", pose[TAIL], 0, 0);
        bones.turn("left_front", pose[STRIDE], 0, -pose[SPLAY]);
        bones.turn("right_back", pose[STRIDE], 0, pose[SPLAY]);
        bones.turn("right_front", -pose[STRIDE], 0, pose[SPLAY]);
        bones.turn("left_back", -pose[STRIDE], 0, -pose[SPLAY]);
    }
}
