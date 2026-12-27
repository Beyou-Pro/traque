package dev.wyverncraft.client.rules;

import dev.wyverncraft.beast.rules.WheelPart;

import java.util.List;

/** Choosing a part with the mouse alone: the direction it has moved in since the wheel opened, whatever the size of the wheel. */
public final class Wheel {
    /** In pixels of the mouse at the ordinary sensitivity. Closer than this is the middle part. */
    static final double DEAD_ZONE = 14;
    /** The mouse goes no further, so that coming back to the middle or to the other side is always as quick. */
    static final double FARTHEST = 42;
    /** Less than this is a hand that rests on the mouse. */
    private static final double RESTING = 3;

    private final List<WheelPart> parts;
    private int chosen;
    private double x, y;
    private boolean moved;

    /** @param chosen what is chosen as long as the mouse does not move */
    public Wheel(List<WheelPart> parts, int chosen) {
        this.parts = parts;
        this.chosen = chosen;
    }

    /** @param toY down */
    public void move(double toX, double toY) {
        x += toX;
        y += toY;
        double far = Math.hypot(x, y);
        if (far > FARTHEST) {
            x *= FARTHEST / far;
            y *= FARTHEST / far;
        }
        moved |= far > RESTING;
        int at = moved ? at(parts, x, y) : -1;
        chosen = at < 0 ? chosen : at;
    }

    /** Whether the player chose something, even the same part. */
    public boolean hasMoved() {
        return moved;
    }

    public int chosen() {
        return chosen;
    }

    /** From -1 to 1, where the mouse is between the middle of the wheel and its edge. */
    public double x() {
        return x / FARTHEST;
    }

    public double y() {
        return y / FARTHEST;
    }

    /** The part in this direction, or -1 in the middle of a wheel that has nothing there. */
    static int at(List<WheelPart> parts, double x, double y) {
        if (Math.hypot(x, y) < DEAD_ZONE) {
            return middle(parts);
        }
        double angle = Math.toDegrees(Math.atan2(x, -y));
        int nearest = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).angle() != WheelPart.CENTRE) {
                double away = Math.abs(turn(angle, parts.get(i).angle()));
                if (away < least) {
                    least = away;
                    nearest = i;
                }
            }
        }
        return nearest < 0 ? middle(parts) : nearest;
    }

    private static int middle(List<WheelPart> parts) {
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).angle() == WheelPart.CENTRE) {
                return i;
            }
        }
        return -1;
    }

    /** Where the sector of an outer part begins and ends, clockwise from the top: halfway to its neighbours. */
    public static double[] sector(List<WheelPart> parts, int index) {
        double at = parts.get(index).angle(), before = 360, after = 360;
        for (int i = 0; i < parts.size(); i++) {
            double other = parts.get(i).angle();
            if (i != index && other != WheelPart.CENTRE) {
                after = Math.min(after, positive(other - at));
                before = Math.min(before, positive(at - other));
            }
        }
        return new double[] {at - before / 2, at + after / 2};
    }

    /** From -180 to 180. */
    private static double turn(double from, double to) {
        double turn = positive(to - from);
        return turn > 180 ? turn - 360 : turn;
    }

    private static double positive(double angle) {
        return (angle % 360 + 360) % 360;
    }
}
