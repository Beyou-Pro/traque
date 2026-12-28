package dev.wyverncraft.hub.folk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

import java.util.Comparator;
import java.util.List;

/**
 * Something the cook makes, in {@code data/<namespace>/wyverncraft/dish/<name>.json}. Read when the world opens.
 *
 * @param price in emeralds
 */
public record Dish(ItemStack item, int price) {
    static final ResourceKey<Registry<Dish>> DISHES = ResourceKey.createRegistryKey(Wyverncraft.id("dish"));

    private static final Codec<Dish> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Dish::item),
            ExtraCodecs.POSITIVE_INT.fieldOf("price").forGetter(Dish::price)).apply(fields, Dish::new));

    /** The client gets them too: its screen shows them. */
    static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(DISHES, CODEC, CODEC);
    }

    /** From the cheapest, ours first. The same on both sides: the client orders by the position in this list. */
    public static List<Holder.Reference<Dish>> menu(RegistryAccess registries) {
        return registries.registryOrThrow(DISHES).holders().sorted(Comparator.<Holder.Reference<Dish>>comparingInt(dish -> dish.value().price)
                .thenComparing(dish -> !dish.key().location().getNamespace().equals(Wyverncraft.ID)).thenComparing(dish -> dish.key().location())).toList();
    }
}
