package dev.wyverncraft.client.rules;

/** How much room a camera takes between the walls: it gives way at once, never through a wall, and comes back softly. */
public final class Slack {
    private static final double HALF_LIFE = 0.12, CLOSE = 0.005;

    /** Below zero, nothing was measured yet. */
    private double room = -1;

    /** @param free what the walls leave now */
    public double take(double free, double seconds) {
        room = room < 0 || free < room ? free : Ease.towards(room, free, HALF_LIFE, seconds, CLOSE);
        return room;
    }

    public void forget() {
        room = -1;
    }
}
