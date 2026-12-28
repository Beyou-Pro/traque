package dev.wyverncraft.beast;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The damage that each part of one beast has taken, and what broke. */
public final class BeastBreaks {
    private final List<BeastPart> parts;
    private final Map<BeastPart, Float> damage = new HashMap<>();

    public BeastBreaks(List<BeastPart> parts) {
        this.parts = parts;
    }

    public float damage(BeastPart part) {
        return damage.getOrDefault(part, 0f);
    }

    public boolean isBroken(BeastPart part) {
        return damage(part) >= part.strength();
    }

    /** Whether this very blow breaks the part. */
    public boolean hurt(BeastPart part, float amount) {
        if (isBroken(part) || amount <= 0) {
            return false;
        }
        damage.put(part, Math.min(damage(part) + amount, part.strength()));
        return isBroken(part);
    }

    /** Everything is as it was at first. */
    void mend() {
        damage.clear();
    }

    /** One bit for each broken part, by its place in the species: what clients know. */
    public int mask() {
        int mask = 0;
        for (int i = 0; i < parts.size(); i++) {
            mask |= isBroken(parts.get(i)) ? 1 << i : 0;
        }
        return mask;
    }

    public boolean isBroken(int mask, BeastPart part) {
        int place = parts.indexOf(part);
        return place >= 0 && (mask >> place & 1) != 0;
    }

    CompoundTag save() {
        var saved = new CompoundTag();
        for (BeastPart part : parts) {
            if (damage(part) > 0) {
                saved.putFloat(part.name(), damage(part));
            }
        }
        return saved;
    }

    void load(CompoundTag saved) {
        parts.forEach(part -> damage.put(part, saved.getFloat(part.name())));
    }
}
