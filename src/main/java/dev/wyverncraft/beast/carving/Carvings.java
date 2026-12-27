package dev.wyverncraft.beast.carving;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** How many times each player has carved one carcass, and whose it is. A client only knows about itself. */
public final class Carvings {
    private static final String TAG = "Carved", OWNERS_TAG = "CarvedBy";

    private final int each;
    private final Map<UUID, Integer> taken = new HashMap<>();
    /** The only ones who may carve it, or null for everybody. */
    @Nullable
    private Set<UUID> owners;

    /** @param each number of carvings that every player has */
    public Carvings(int each) {
        this.each = each;
    }

    /** From now on nobody else gets anything from it. */
    public void keepFor(Collection<UUID> hunters) {
        owners = Set.copyOf(hunters);
    }

    public boolean isFor(UUID player) {
        return owners == null || owners.contains(player);
    }

    public int left(UUID player) {
        return !isFor(player) ? 0 : Math.max(0, each - taken.getOrDefault(player, 0));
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
        if (owners != null) {
            var list = new ListTag();
            owners.forEach(owner -> list.add(NbtUtils.createUUID(owner)));
            into.put(OWNERS_TAG, list);
        }
    }

    public void load(CompoundTag from) {
        taken.clear();
        owners = from.contains(OWNERS_TAG, Tag.TAG_LIST) ? from.getList(OWNERS_TAG, Tag.TAG_INT_ARRAY).stream().map(NbtUtils::loadUUID)
                .collect(Collectors.toUnmodifiableSet()) : null;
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
