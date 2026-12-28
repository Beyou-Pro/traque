package dev.wyverncraft.api;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/** The five pieces of a set, see {@link ArmourSetBuilder}. */
public record ArmourPieces(DeferredItem<Item> helmet, DeferredItem<Item> chestplate, DeferredItem<Item> belt, DeferredItem<Item> leggings,
                           DeferredItem<Item> boots) {
    public List<DeferredItem<Item>> all() {
        return List.of(helmet, chestplate, belt, leggings, boots);
    }
}
