package com.example.huntaddon;

import dev.wyverncraft.hub.folk.TownRole;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Somebody new at the hub. The trade for the merchant, the dish for the cook and the recipe for the forge need no code: they are in
 * {@code data/huntaddon/wyverncraft/shop}, {@code data/huntaddon/wyverncraft/dish} and {@code data/huntaddon/recipe}.
 */
public final class ExampleTown {
    private static final DeferredRegister<TownRole> ROLES = DeferredRegister.create(TownRole.REGISTRY, HuntAddon.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntAddon.ID);

    /** Heals who clicks. Also {@code /summon wyverncraft:townsfolk ~ ~ ~ {Role:"huntaddon:healer"}}. */
    public static final DeferredHolder<TownRole, TownRole> HEALER = ROLES.register("healer", () -> new TownRole((hunter, healer) -> {
        hunter.heal(hunter.getMaxHealth());
        hunter.displayClientMessage(Component.translatable("message.huntaddon.healed"), true);
    }));
    public static final DeferredItem<Item> HEALER_EGG = TownRole.egg(ITEMS, HEALER, 0xF0F0F0, 0xC03030);

    private ExampleTown() {}

    static void register(IEventBus modBus) {
        ROLES.register(modBus);
        ITEMS.register(modBus);
    }
}
