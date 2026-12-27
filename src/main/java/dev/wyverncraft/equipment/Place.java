package dev.wyverncraft.equipment;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** The slots of the equipment. New ones go at the end: the order is that of the packets and of the inventory menu. */
public enum Place {
    WEAPON("greatswords", "greatsword"), HELMET("helmets"), CHEST("chestplates"), GLOVES("gloves"), BELT("belts"),
    LEGGINGS("leggings"), TALISMAN("talismans");

    /** Under this name in the saved player and in the files: never rename it. */
    public final String key = name().toLowerCase(Locale.ROOT);
    private final TagKey<Item> accepted;
    /** Outline shown while it is empty. */
    public final ResourceLocation outline;

    Place(String tag, String outline) {
        accepted = TagKey.create(Registries.ITEM, Wyverncraft.id(tag));
        this.outline = Wyverncraft.id("item/empty_slot_" + outline);
    }

    Place(String tag) {
        accepted = TagKey.create(Registries.ITEM, Wyverncraft.id(tag));
        outline = Wyverncraft.id("item/empty_slot_" + key);
    }

    public boolean accepts(ItemStack stack) {
        return stack.is(accepted);
    }

    /** Where this item is worn, or null. */
    @Nullable
    public static Place of(ItemStack stack) {
        for (Place place : values()) {
            if (place.accepts(stack)) {
                return place;
            }
        }
        return null;
    }
}
