package dev.wyverncraft.beast;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The wounds of one beast. Blows on the same part add up until a wound opens there; it closes by itself, or
 * under too many ordinary blows, or bursts under a focus attack. Unlike
 * what {@link BeastBreaks} counts, it can happen again and again, on every part, broken or not.
 */
public final class BeastWounds {
    /**
     * @param threshold damage that opens the first wound of a part
     * @param growth    factor of that damage after each wound of the same part
     * @param ticks     how long a wound stays open
     * @param holds     damage of ordinary blows after which an open wound closes
     */
    public record Limits(float threshold, float growth, int ticks, float holds) {}

    /** What a blow did. */
    public enum Change { NONE, OPENED, CLOSED }

    /**
     * @param damage what the blows add up to since the last wound, or on the open one
     * @param times  how many wounds this part has had
     * @param left   ticks before the wound closes, 0 without one
     * @param seized whether a focus attack already holds it
     */
    private record Wear(float damage, int times, int left, boolean seized) {
        private static final Wear NONE = new Wear(0, 0, 0, false);

        private Wear closed() {
            return new Wear(0, times, 0, false);
        }
    }

    private static final String DAMAGE_TAG = "Damage", TIMES_TAG = "Times", LEFT_TAG = "Left";

    private final List<BeastPart> parts;
    private final Map<BeastPart, Wear> wear = new HashMap<>();

    public BeastWounds(List<BeastPart> parts) {
        this.parts = parts;
    }

    private Wear of(BeastPart part) {
        return wear.getOrDefault(part, Wear.NONE);
    }

    public boolean isOpen(BeastPart part) {
        return of(part).left > 0;
    }

    /** Whether a focus attack can take hold of it: only one can. */
    public boolean isFree(BeastPart part) {
        return isOpen(part) && !of(part).seized;
    }

    public float damage(BeastPart part) {
        return of(part).damage;
    }

    /** What opens the next wound of this part. */
    public float threshold(BeastPart part, Limits limits) {
        return limits.threshold * (float) Math.pow(limits.growth, of(part).times);
    }

    /** One blow on this part. A wound that a focus attack holds does not close under the blows of the others. */
    public Change hurt(BeastPart part, float amount, Limits limits) {
        Wear now = of(part);
        if (now.seized || amount <= 0) {
            return Change.NONE;
        }
        if (now.damage + amount < (now.left > 0 ? limits.holds : threshold(part, limits))) {
            wear.put(part, new Wear(now.damage + amount, now.times, now.left, false));
            return Change.NONE;
        }
        if (now.left > 0) {
            close(part);
            return Change.CLOSED;
        }
        open(part, limits.ticks);
        return Change.OPENED;
    }

    public void open(BeastPart part, int ticks) {
        wear.put(part, new Wear(0, of(part).times + 1, ticks, false));
    }

    /** It closes this soon, even if the attack never goes to its end. */
    public void seize(BeastPart part, int ticks) {
        if (isOpen(part)) {
            wear.put(part, new Wear(0, of(part).times, ticks, true));
        }
    }

    public void close(BeastPart part) {
        wear.computeIfPresent(part, (any, now) -> now.closed());
    }

    /** As if nobody had ever fought it. */
    void mend() {
        wear.clear();
    }

    public void tick() {
        wear.replaceAll((part, now) -> now.left == 0 ? now : now.left == 1 ? now.closed() : new Wear(now.damage, now.times, now.left - 1, now.seized));
    }

    /** One bit for each part with an open wound, by its place in the species: what clients know. */
    public int mask() {
        int mask = 0;
        for (int i = 0; i < parts.size(); i++) {
            mask |= isOpen(parts.get(i)) ? 1 << i : 0;
        }
        return mask;
    }

    CompoundTag save() {
        var saved = new CompoundTag();
        wear.forEach((part, now) -> {
            var one = new CompoundTag();
            one.putFloat(DAMAGE_TAG, now.damage);
            one.putInt(TIMES_TAG, now.times);
            one.putInt(LEFT_TAG, now.left);
            saved.put(part.name(), one);
        });
        return saved;
    }

    void load(CompoundTag saved) {
        wear.clear();
        for (BeastPart part : parts) {
            if (saved.contains(part.name())) {
                CompoundTag one = saved.getCompound(part.name());
                wear.put(part, new Wear(one.getFloat(DAMAGE_TAG), one.getInt(TIMES_TAG), one.getInt(LEFT_TAG), false));
            }
        }
    }
}
