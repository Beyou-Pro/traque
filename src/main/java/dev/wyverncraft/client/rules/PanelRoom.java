package dev.wyverncraft.client.rules;

/**
 * Where the panels of the equipment go, beside the inventory. Each one takes a side. When only one side has room, one panel says it all, and
 * without any room there is none: the smallest windows keep their inventory as it was.
 *
 * @param left  width of the panel on the left, 0 for none
 * @param right width of the panel on the right, 0 for none
 */
public record PanelRoom(int left, int right) {
    public static final int LEAST = 112, MOST = 150;
    /** Kept free on both sides of a panel. */
    public static final int GAP = 2;

    /** @param left, right pixels that nothing else uses on each side of the inventory */
    public static PanelRoom of(int left, int right) {
        return new PanelRoom(width(left), width(right));
    }

    private static int width(int free) {
        int width = Math.min(MOST, free - 2 * GAP);
        return width < LEAST ? 0 : width;
    }

    public boolean both() {
        return left > 0 && right > 0;
    }

    public boolean none() {
        return left == 0 && right == 0;
    }
}
