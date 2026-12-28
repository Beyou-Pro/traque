package dev.wyverncraft.beast.rules;

import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static dev.wyverncraft.beast.rules.BloodClawMove.*;

/** What the BloodClaw does next. Distances are in blocks from its middle, for one of the ordinary size. */
public final class BloodClawMind {
    /** Closer than the first one it slashes, up to the second it rushes, up to the third it leaps. Further, it only runs. */
    public static final double CONTACT = 4.6, MIDDLE = 8, FAR = 16;
    /** Of going on with a second attack in the ordinary state. In its fury it always does. */
    public static final double CHAINS = 0.6;
    /** Besides the others, whose sum is 100. */
    private static final double FLURRY_WEIGHT = 25, FLURRY_AFTER_FEAST = 2;

    /**
     * What it knows when it chooses.
     *
     * @param wall     there is one to cling to
     * @param flanked  two hunters or more are beside or behind it
     * @param feasted  its fury comes from its feast
     */
    public record Scene(double distance, boolean wall, boolean flanked, boolean fury, boolean tired, boolean feasted) {}

    @Nullable
    private BloodClawMove last;
    private int inARow;

    /** To call each time a move begins. */
    public void began(BloodClawMove move) {
        inARow = move == last ? inARow + 1 : 1;
        last = move;
    }

    /** Never three times the same in a row. */
    private boolean isWorn(BloodClawMove move) {
        return move == last && inARow >= 2;
    }

    /**
     * Its next attack, or null to come closer without attacking.
     *
     * @param random from 0 to 1 excluded
     */
    @Nullable
    public BloodClawMove choose(Scene scene, double random) {
        Map<BloodClawMove, Double> weights = weights(scene);
        weights.keySet().removeIf(this::isWorn);
        double approach = !scene.tired && scene.distance > MIDDLE && scene.distance <= FAR ? 20 : 0;
        double left = random * (weights.values().stream().mapToDouble(weight -> weight).sum() + approach);
        for (var each : weights.entrySet()) {
            left -= each.getValue();
            if (left < 0) {
                return each.getKey();
            }
        }
        return null;
    }

    private static Map<BloodClawMove, Double> weights(Scene scene) {
        Map<BloodClawMove, Double> weights = new EnumMap<>(BloodClawMove.class);
        double distance = scene.distance;
        if (distance > FAR) {
            return weights;
        }
        if (scene.tired) {
            if (distance <= CONTACT) {
                weights.put(SLASH, 60.0);
            }
            if (distance <= MIDDLE) {
                weights.put(BITE, 40.0);
            }
            return weights;
        }
        if (distance <= CONTACT) {
            weights.put(SLASH, 45.0);
            weights.put(FEINT, 20.0);
            weights.put(SWEEP, scene.flanked ? 40.0 : 20);
            weights.put(SLAM, 15.0);
        } else {
            boolean middle = distance <= MIDDLE;
            double wall = middle ? 20 : 40;
            if (middle) {
                weights.put(BITE, 50.0);
            }
            weights.put(POUNCE, (middle ? 30 : 40) + (scene.wall ? 0 : wall));
            if (scene.wall) {
                weights.put(RICOCHET, wall);
            }
            // Those around it are hit by the tail, wherever its target is.
            if (scene.flanked) {
                weights.put(SWEEP, 20.0);
            }
        }
        if (scene.fury && distance <= MIDDLE) {
            weights.put(FLURRY, FLURRY_WEIGHT * (scene.feasted ? FLURRY_AFTER_FEAST : 1));
        }
        return weights;
    }

    /** What follows an attack at once. Empty when it stops there. */
    public static List<BloodClawMove> chain(BloodClawMove first, boolean fury, boolean tired, double random) {
        if (tired || !fury && random >= CHAINS) {
            return List.of();
        }
        return switch (first) {
            case SLASH -> fury ? List.of(SLASH, BITE) : List.of(BITE);
            case FEINT -> fury ? List.of() : List.of(SLASH);
            case POUNCE -> fury ? List.of(SLASH, FEINT, SLAM) : List.of(SWEEP);
            case RICOCHET -> fury ? List.of(SWEEP, BITE) : List.of();
            default -> List.of();
        };
    }
}
