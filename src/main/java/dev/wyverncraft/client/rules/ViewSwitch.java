package dev.wyverncraft.client.rules;

/**
 * Which view of the game to show as the weapon comes out and goes back. What the player chooses with the key of the game always wins, until
 * the weapon is drawn again.
 */
public final class ViewSwitch<V> {
    private final V hunting;
    /** What the player had before we changed it, or null when the view on screen is their own choice. */
    private V before;
    private boolean out;

    public ViewSwitch(V hunting) {
        this.hunting = hunting;
    }

    /**
     * Once per tick.
     *
     * @param shown    the view on screen now
     * @param out      whether the weapon is out
     * @param switches whether the player wants the view to change by itself
     * @return the view to show from now on, often the same
     */
    public V tick(V shown, boolean out, boolean switches) {
        boolean drawn = out && !this.out, sheathed = !out && this.out;
        this.out = out;
        if (before != null && shown != hunting) {
            before = null;
        }
        if (drawn && switches && shown != hunting) {
            before = shown;
            return hunting;
        }
        if (sheathed && before != null) {
            V back = before;
            before = null;
            return back;
        }
        return shown;
    }

    /** The view the player had, when leaving in the middle of a fight, or null when nothing has to change. */
    public V leave() {
        V back = before;
        before = null;
        out = false;
        return back;
    }
}
