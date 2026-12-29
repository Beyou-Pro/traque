package dev.wyverncraft.api;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.content.Jewels;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * Our tabs of the creative inventory, after those of the game. Each part of the mod, and each addon, puts its items there with
 * {@code BuildCreativeModeTabContentsEvent}.
 */
public final class HunterTabs {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Wyverncraft.ID);

    public static final ResourceKey<CreativeModeTab> WEAPONS = tab("weapons", CreativeModeTabs.SPAWN_EGGS, () -> Greatswords.HUNTERS_GREATSWORD);
    /** The talismans too: they are worn. */
    public static final ResourceKey<CreativeModeTab> ARMOUR = tab("armour", WEAPONS, () -> HunterArmour.WAYFARER_CHESTPLATE);
    /** Everything that has no tab of its own: supplies, tools and blocks. */
    public static final ResourceKey<CreativeModeTab> ITEMS = tab("items", ARMOUR, () -> Bestiary.BOOK);
    /** What the beasts leave. */
    public static final ResourceKey<CreativeModeTab> LOOT = tab("loot", ITEMS, () -> Beasts.TALON);
    public static final ResourceKey<CreativeModeTab> JEWELS = tab("jewels", LOOT, () -> Jewels.JEWELS.getFirst());
    /** Those of the beasts, then those of the people of the hub. */
    public static final ResourceKey<CreativeModeTab> EGGS = tab("eggs", JEWELS, () -> Beasts.CORVALITH_EGG);

    private HunterTabs() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    private static ResourceKey<CreativeModeTab> tab(String name, ResourceKey<CreativeModeTab> before, Supplier<ItemLike> icon) {
        return TABS.register(name, () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.wyverncraft." + name))
                .withTabsBefore(before).icon(() -> icon.get().asItem().getDefaultInstance()).build()).getKey();
    }
}
