package dev.wyverncraft.equipment;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * The slots of the equipment that the game does not have. The four other pieces of armour go in its own slots.
 * New ones go at the end: the order is that of the packets and of the inventory menu.
 */
public enum Place {
    WEAPON(WeaponFamilies::isWeapon), BELT("belts"), TALISMAN("talismans");

    /** Under this name in the saved player and in the files: never rename it. */
    public final String key = name().toLowerCase(Locale.ROOT);
    private final Predicate<ItemStack> accepted;
    /** Outline shown while it is empty. */
    public final ResourceLocation outline = Wyverncraft.id("item/empty_slot_" + key);

    Place(Predicate<ItemStack> accepted) {
        this.accepted = accepted;
    }

    Place(TagKey<Item> items) {
        this(stack -> stack.is(items));
    }

    Place(String tag) {
        this(TagKey.create(Registries.ITEM, Wyverncraft.id(tag)));
    }

    public boolean accepts(ItemStack stack) {
        return accepted.test(stack);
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
