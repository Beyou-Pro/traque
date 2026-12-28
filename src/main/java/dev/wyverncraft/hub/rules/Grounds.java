package dev.wyverncraft.hub.rules;

import java.util.stream.IntStream;

/** The hub on the land: how big it is, what land it wants, and how the land comes down or up to it. */
public final class Grounds {
    /** Nothing appears nor fights this close to the middle. Flat distance, in blocks. */
    public static final int PEACE = 100;
    /** Of the structure. Its ground is this high in it, and people arrive there, looking north. */
    public static final int SIZE = 56, HEIGHT = 40, GROUND = 6, ARRIVAL_X = 28, ARRIVAL_Z = 50;
    /** Around it, the land goes from the level of the hub to its own. */
    public static final int SLOPE = 14;

    /** Places that are tried, further and further from where the world would begin. */
    public static final int TRIES = 2500, STEP = 24;
    /** Highest minus lowest ground that is fine at the first try, and one more for each of these tries. */
    private static final int EVEN = 4, TRIES_FOR_ONE = 60;

    private Grounds() {}

    public static boolean isInside(double dx, double dz) {
        return dx * dx + dz * dz <= (double) PEACE * PEACE;
    }

    /** Close and a little uneven is better than flat and far away. */
    public static boolean isEven(int unevenness, int tries) {
        return unevenness <= EVEN + tries / TRIES_FOR_ONE;
    }

    /** The places to try form a square spiral around 0, 0. */
    public static int[] spiral(int index) {
        if (index == 0) {
            return new int[] {0, 0};
        }
        int ring = (int) Math.ceil((Math.sqrt(index + 1) - 1) / 2), side = 2 * ring, first = (side - 1) * (side - 1), along = index - first;
        return switch (along / side) {
            case 0 -> new int[] {ring, -ring + 1 + along};
            case 1 -> new int[] {ring - 1 - along % side, ring};
            case 2 -> new int[] {-ring, ring - 1 - along % side};
            default -> new int[] {-ring + 1 + along % side, -ring};
        };
    }

    public static int middle(int... heights) {
        return IntStream.of(heights).sorted().toArray()[heights.length / 2];
    }

    /** How far a column is from the hub, 0 inside. Counted from its corner with the lowest x and z. */
    public static double outside(int x, int z) {
        int dx = Math.max(Math.max(-x, x - SIZE + 1), 0), dz = Math.max(Math.max(-z, z - SIZE + 1), 0);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The new height of a column, given how far it is from the hub. Never further than it was. */
    public static int height(int hub, int natural, double outside) {
        double t = Math.min(1, outside / (SLOPE + 1));
        return (int) Math.round(hub + (natural - hub) * t * t * (3 - 2 * t));
    }
}
