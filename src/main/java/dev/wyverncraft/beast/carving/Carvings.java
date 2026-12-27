package dev.wyverncraft.beast.carving;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** How many times each player has carved one carcass. A client only knows about itself. */
public final class Carvings {
    private static final String TAG = "Carved";

    private final int each;
    private final Map<UUID, Integer> taken = new HashMap<>();

    /** @param each number of carvings that every player has */
    public Carvings(int each) {
        this.each = each;
    }

    public int left(UUID player) {
        return Math.max(0, each - taken.getOrDefault(player, 0));
    }

    public void setLeft(UUID player, int left) {
        taken.put(player, each - left);
    }

    /** Takes one carving of this player, and tells whether there was one. */
    boolean take(UUID player) {
        if (left(player) == 0) {
            return false;
        }
        taken.merge(player, 1, Integer::sum);
        return true;
    }

    public void save(CompoundTag into) {
        var players = new CompoundTag();
        taken.forEach((player, count) -> players.putInt(player.toString(), count));
        into.put(TAG, players);
    }

    public void load(CompoundTag from) {
        taken.clear();
        CompoundTag players = from.getCompound(TAG);
        for (String player : players.getAllKeys()) {
            try {
                taken.put(UUID.fromString(player), players.getInt(player));
            } catch (IllegalArgumentException ignored) {
                // Written by hand: nobody has this name.
            }
        }
    }
}
