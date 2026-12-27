package dev.wyverncraft.beast.carving;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** An entity that hunters can carve: a dead beast, or something cut off a living one. */
public interface Carcass {
    /** Both sides. */
    boolean isCarvable();

    /** What a hunter can look at and reach. Both sides. */
    List<AABB> carvingBoxes();

    Carvings carvings();

    /** What one carving gives. */
    ResourceKey<LootTable> carvingLoot();
}
