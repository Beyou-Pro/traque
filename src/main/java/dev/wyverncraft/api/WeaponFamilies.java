package dev.wyverncraft.api;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.Moveset;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.RegistryBuilder;
import org.jetbrains.annotations.Nullable;

/** The registry of the {@link WeaponFamily families}, and the one way to know what an item is worth as a weapon. */
public final class WeaponFamilies {
    /** For your own {@code DeferredRegister.create(WeaponFamilies.KEY, "your_mod")}. */
    public static final ResourceKey<Registry<WeaponFamily>> KEY = ResourceKey.createRegistryKey(Wyverncraft.id("weapon_family"));
    /** Known to both sides with the same numbers, or the client cannot join. */
    public static final Registry<WeaponFamily> REGISTRY = new RegistryBuilder<>(KEY).sync(true).create();

    private WeaponFamilies() {}

    /** The family of this item, or null when it is not one of our weapons. The first registered one, for an item in the tags of several. */
    @Nullable
    public static WeaponFamily of(ItemStack stack) {
        if (!stack.isEmpty()) {
            for (WeaponFamily family : REGISTRY) {
                if (stack.is(family.items())) {
                    return family;
                }
            }
        }
        return null;
    }

    /** Whether it goes in the slot of the weapon. */
    public static boolean isWeapon(ItemStack stack) {
        return of(stack) != null;
    }

    /** What this item can do. {@link Moveset#NONE} when it is not a weapon. */
    public static Moveset moves(ItemStack stack) {
        WeaponFamily family = of(stack);
        return family == null ? Moveset.NONE : family.moves();
    }
}
