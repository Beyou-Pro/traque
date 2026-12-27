package dev.wyverncraft.beast.rules;

import java.util.EnumMap;
import java.util.Map;

/** The damage that each part of one Corvalith has taken, and what broke. */
public final class CorvalithBreaks {
    /** Out of its 500 health. The body never breaks. */
    private static final Map<BeastPart, Float> STRENGTH =
            Map.of(BeastPart.TAIL, 130f, BeastPart.HEAD, 110f, BeastPart.LEFT_LEG, 80f, BeastPart.RIGHT_LEG, 80f);

    private final Map<BeastPart, Float> damage = new EnumMap<>(BeastPart.class);

    /** Damage that breaks this part, infinite for what cannot break. */
    public static float strength(BeastPart part) {
        return STRENGTH.getOrDefault(part, Float.POSITIVE_INFINITY);
    }

    public float damage(BeastPart part) {
        return damage.getOrDefault(part, 0f);
    }

    public boolean isBroken(BeastPart part) {
        return damage(part) >= strength(part);
    }

    /** Whether this very blow breaks the part. */
    public boolean hurt(BeastPart part, float amount) {
        if (isBroken(part) || amount <= 0) {
            return false;
        }
        damage.put(part, Math.min(damage(part) + amount, strength(part)));
        return isBroken(part);
    }

    public void set(BeastPart part, float amount) {
        damage.put(part, amount);
    }

    /** One bit for each broken part, by its place in the enum: what clients know. */
    public int mask() {
        int mask = 0;
        for (BeastPart part : BeastPart.values()) {
            mask |= isBroken(part) ? 1 << part.ordinal() : 0;
        }
        return mask;
    }

    public static boolean isBroken(int mask, BeastPart part) {
        return (mask >> part.ordinal() & 1) != 0;
    }
}
