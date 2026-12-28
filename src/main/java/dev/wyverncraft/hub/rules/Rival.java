package dev.wyverncraft.hub.rules;

import java.util.random.RandomGenerator;

/** How a computer opponent presses: about as fast as somebody would, with better and worse moments. */
public final class Rival {
    public enum Level {
        EASY(4.5f), MEDIUM(6), HARD(7.5f);

        /** Presses per second, on average. */
        public final float speed;

        Level(float speed) {
            this.speed = speed;
        }

        /** Harder after each win in a row. */
        public static Level after(int wins) {
            return values()[Math.min(wins, values().length - 1)];
        }
    }

    /** The speed goes up and down by at most this part of itself. */
    static final float SWING = 0.3f;
    private static final int SHORTEST_MOOD = 12, LONGEST_MOOD = 36;

    private final Level level;
    private final RandomGenerator random;
    private float mood, wanted, ready;
    private int moodLeft;

    public Rival(Level level, RandomGenerator random) {
        this.level = level;
        this.random = random;
    }

    /** To call every tick while the hands pull. @return whether it presses now */
    public boolean tick() {
        if (moodLeft-- <= 0) {
            moodLeft = random.nextInt(SHORTEST_MOOD, LONGEST_MOOD + 1);
            wanted = (random.nextFloat() * 2 - 1) * SWING;
        }
        mood += (wanted - mood) * 0.15f;
        ready += level.speed / 20 * (1 + mood) * (0.7f + 0.6f * random.nextFloat());
        if (ready < 1) {
            return false;
        }
        ready--;
        return true;
    }
}
