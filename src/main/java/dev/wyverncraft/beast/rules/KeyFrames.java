package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;

import java.util.List;

/** Poses written at some ticks, and everything between them. A pose is a list of numbers: each creature knows what its own mean. */
@AddonApi
public record KeyFrames(List<Key> keys) {
    /** The way a pose is reached. */
    @AddonApi
    public enum Ease {
        SMOOTH, FALL, SETTLE;

        /** @param t from 0 to 1 */
        public float apply(float t) {
            return switch (this) {
                case SMOOTH -> t * t * (3 - 2 * t);
                case FALL -> t * t;
                case SETTLE -> 1 - (1 - t) * (1 - t) * (1 - t);
            };
        }
    }

    /** @param pose reached at this tick. Numbers left out at the end are 0, so that nothing is standing still. */
    @AddonApi
    public record Key(float tick, Ease ease, float... pose) {
        public Key(float tick, float... pose) {
            this(tick, Ease.SMOOTH, pose);
        }

        private float at(int index) {
            return index < pose.length ? pose[index] : 0;
        }
    }

    public KeyFrames(Key... keys) {
        this(List.of(keys));
    }

    /** The pose at this moment. It stays on the first and on the last one. */
    public void at(float ticks, float[] out) {
        int next = 1;
        while (next < keys.size() - 1 && ticks > keys.get(next).tick) {
            next++;
        }
        Key from = keys.get(next - 1), to = keys.get(next);
        float t = to.ease.apply(Math.clamp((ticks - from.tick) / (to.tick - from.tick), 0f, 1f));
        for (int i = 0; i < out.length; i++) {
            out[i] = from.at(i) + t * (to.at(i) - from.at(i));
        }
    }

    /** From 0 to 1, slow at both ends. */
    public static float smooth(float t) {
        return Ease.SMOOTH.apply(Math.clamp(t, 0f, 1f));
    }
}
