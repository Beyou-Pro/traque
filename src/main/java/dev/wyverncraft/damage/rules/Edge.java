package dev.wyverncraft.damage.rules;

import java.util.List;

/**
 * How sharp a weapon can be. A point is lost with each blow of the blade that lands, two on a hard part.
 *
 * @param points of each {@link Sharpness}, from RED on. A shorter list means that the weapon never gets sharper.
 */
public record Edge(List<Integer> points) {
    /** For a weapon that says nothing about itself. */
    public static final Edge ORDINARY = new Edge(List.of(30, 30, 40, 50));

    public Edge {
        points = List.copyOf(points);
        if (points.isEmpty() || points.size() > Sharpness.values().length || points.stream().anyMatch(n -> n < 0)
                || points.stream().mapToInt(Integer::intValue).sum() <= 0) {
            throw new IllegalArgumentException("Not an edge: " + points);
        }
    }

    public int max() {
        return points.stream().mapToInt(Integer::intValue).sum();
    }

    /** @param lost points lost since the last sharpening. The edge never gets worse than its first level. */
    public Sharpness level(int lost) {
        int left = left(lost);
        for (int i = 0; i < points.size(); i++) {
            left -= points.get(i);
            if (left <= 0 && points.get(i) > 0) {
                return Sharpness.values()[i];
            }
        }
        throw new IllegalStateException();
    }

    public int left(int lost) {
        return Math.clamp(max() - lost, 0, max());
    }

    /** Points left before the next worse level. */
    public int leftInLevel(int lost) {
        int left = left(lost);
        for (int length : points) {
            if (left <= length) {
                return left;
            }
            left -= length;
        }
        return left;
    }

    public static int cost(float zone) {
        return zone < HitZones.HARD_BELOW ? 2 : 1;
    }
}
