package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.GalevoltCharge.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

import static dev.wyverncraft.beast.rules.GalevoltMove.*;

/** What the Galevolt does next. Distances are in blocks from its middle, for one of the ordinary size, angles in degrees from its front. */
public final class GalevoltMind {
    /** Up to the first one its wings reach. Up to the second it leaps and charges, up to the third its beam goes. Further, it only comes closer. */
    public static final double CONTACT = 7, MIDDLE = 16, FAR = 28;
    /** It dives and glides on whoever is this close, on the ground. */
    public static final double DIVES = 20;
    /** Its beam and its leaps would go over whoever is closer than this. Straight ahead, up to this angle, both wings can fall. */
    private static final double CLOSEST = 4, AHEAD = 10;
    /** Ticks between two attacks, on the ground then in the air: at least, and up to as much more. */
    private static final int PAUSE = 18, AIR_PAUSE = 26, MORE = 14;
    /** In its rage, and when it is charged. Attacks that follow each other at once in its rage: at most, and how often. */
    private static final double RAGE_PAUSE = 0.6, CHARGED_PAUSE = 0.8, CHAINS = 0.6;
    private static final int CHAINED_PAUSE = 4, MOST_CHAINED = 2;
    /** Of coming closer rather than attacking from here. */
    private static final double APPROACH = 45;

    /**
     * What it knows when it chooses on the ground.
     *
     * @param angle   where its target is, positive to its right
     * @param flanked somebody is beside or behind it
     * @param canFly  nothing keeps it on the ground: the sky is open
     * @param mayFly  it also has been on the ground for long enough
     */
    public record Scene(double distance, double angle, Level level, boolean rage, boolean flanked, boolean canFly, boolean mayFly) {
        boolean isInFront(double within) {
            return Math.abs(angle) <= within;
        }
    }

    @Nullable
    private GalevoltMove last;
    private int chained;

    /** To call each time a move begins. */
    public void began(GalevoltMove move) {
        if (move.isAttack()) {
            last = move;
        }
    }

    /**
     * Its next move on the ground, or null to come closer or to turn first.
     *
     * @param random from 0 to 1 excluded
     */
    @Nullable
    public GalevoltMove choose(Scene scene, double random) {
        if (scene.canFly && scene.level == Level.OVERCHARGED && scene.distance <= FAR && scene.isInFront(50)) {
            // Without waiting: its great beam leaves from the sky, as soon as it is there. Under a roof it keeps it for later.
            return TAKEOFF;
        }
        return draw(weights(scene), scene.distance > CONTACT && scene.distance <= FAR ? APPROACH : 0, random);
    }

    /**
     * Its next attack from the sky, or null when it is too far.
     *
     * @param mayDive it has been there for long enough: a dive ends its flight
     */
    @Nullable
    public GalevoltMove chooseInTheAir(double distance, Level level, boolean mayDive, double random) {
        if (level == Level.OVERCHARGED && distance <= FAR) {
            return ULTIMATE;
        }
        Map<GalevoltMove, Double> weights = new EnumMap<>(GalevoltMove.class);
        if (distance <= DIVES) {
            weights.put(SWOOP, 45.0);
            if (mayDive) {
                weights.put(DIVE, 20.0);
            }
        }
        if (distance <= FAR && level != Level.NORMAL && level != Level.DISCHARGED) {
            weights.put(AIR_BEAM, level == Level.CHARGING ? 40.0 : 60);
        }
        return draw(weights, 0, random);
    }

    /** Never the same twice while there is another. */
    @Nullable
    private GalevoltMove draw(Map<GalevoltMove, Double> weights, double nothing, double random) {
        if (weights.size() > 1) {
            weights.remove(last);
        }
        double left = random * (weights.values().stream().mapToDouble(weight -> weight).sum() + nothing);
        for (var each : weights.entrySet()) {
            left -= each.getValue();
            if (left < 0) {
                return each.getKey();
            }
        }
        return null;
    }

    private static Map<GalevoltMove, Double> weights(Scene scene) {
        Map<GalevoltMove, Double> weights = new EnumMap<>(GalevoltMove.class);
        double distance = scene.distance;
        if (distance > FAR) {
            return weights;
        }
        boolean charged = scene.level == Level.CHARGED || scene.level == Level.OVERCHARGED;
        boolean shoots = charged || scene.level == Level.CHARGING;
        if (distance <= CONTACT) {
            // The wing of the side where its target is comes first.
            if (scene.isInFront(100)) {
                weights.put(LEFT_SWEEP, scene.angle <= 0 ? 30.0 : 12);
                weights.put(RIGHT_SWEEP, scene.angle > 0 ? 30.0 : 12);
            }
            if (scene.isInFront(45)) {
                if (scene.angle < AHEAD) {
                    weights.put(LEFT_SLAM, scene.isInFront(AHEAD) ? 14.0 : 26);
                }
                if (scene.angle > -AHEAD) {
                    weights.put(RIGHT_SLAM, scene.isInFront(AHEAD) ? 14.0 : 26);
                }
                weights.put(PIN, charged ? 24.0 : 16);
            }
            // From so close, both leave the time to go beside or behind it.
            if (distance > CLOSEST && scene.isInFront(30)) {
                weights.put(LEAP, 9.0);
                if (shoots) {
                    weights.put(BEAM, charged ? 24.0 : 12);
                }
            }
            weights.put(TAIL_SWEEP, !scene.isInFront(90) ? 90.0 : scene.flanked ? 40 : 12);
            weights.put(DISCHARGE, !scene.isInFront(90) || scene.flanked ? 30.0 : 18);
        } else {
            if (distance <= MIDDLE && scene.isInFront(45)) {
                weights.put(LEAP, 34.0);
            }
            if (distance <= MIDDLE + 4 && scene.isInFront(30)) {
                weights.put(HORN_CHARGE, 70.0);
            }
            if (shoots && scene.isInFront(45)) {
                weights.put(BEAM, charged ? 60.0 : 36);
            }
        }
        if (scene.mayFly) {
            weights.put(TAKEOFF, scene.rage ? 280.0 : 220);
        }
        return weights;
    }

    /**
     * Ticks before the next attack. In its rage some follow each other almost at once, never more than three.
     *
     * @param random from 0 to 1 excluded, each for something else
     */
    public int pause(boolean airborne, Level level, boolean rage, double random, double chance) {
        if (rage && !airborne && chained < MOST_CHAINED && chance < CHAINS) {
            chained++;
            return CHAINED_PAUSE;
        }
        chained = 0;
        double share = (rage ? RAGE_PAUSE : 1) * (level == Level.CHARGED || level == Level.OVERCHARGED ? CHARGED_PAUSE : 1);
        return (int) Math.round(((airborne ? AIR_PAUSE : PAUSE) + random * MORE) * share);
    }

    /** What each of these attacks does more than it says: in its rage, and when it is charged. */
    public static double strength(GalevoltMove move, Level level, boolean rage, int capacity) {
        double strength = rage ? 1.15 : 1;
        if (move == ULTIMATE) {
            return strength * capacity / GalevoltCharge.MOST;
        }
        return level == Level.CHARGED || level == Level.OVERCHARGED ? strength * 1.15 : strength;
    }

    /** How it ends a flight. A dive if it can, half of the time. */
    public GalevoltMove comesDown(double distance, double random) {
        return distance <= DIVES && last != DIVE && random < 0.5 ? DIVE : LANDING;
    }
}
