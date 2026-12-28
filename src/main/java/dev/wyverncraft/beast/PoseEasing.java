package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.KeyFrames;
import net.minecraft.util.Mth;

/** Takes a creature softly from the pose it leaves to one that does not begin like the other ends. */
final class PoseEasing {
    private static final float TICKS = 5;

    private final float[] left;
    private int since = (int) TICKS;

    PoseEasing(int size) {
        left = new float[size];
    }

    /** From this pose, starting now. */
    void leaves(float[] held) {
        since = 0;
        System.arraycopy(held, 0, left, 0, left.length);
    }

    void tick() {
        since++;
    }

    /** What is seen of the new pose at this moment. */
    void apply(float partialTick, float[] out) {
        float eased = KeyFrames.smooth((since + partialTick) / TICKS);
        if (eased < 1) {
            for (int i = 0; i < out.length; i++) {
                out[i] = Mth.lerp(eased, left[i], out[i]);
            }
        }
    }
}
