package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.HunterItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Our talismans. */
public final class Talismans {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final DeferredItem<Item> HUNTERS_TALISMAN = talisman("hunters_talisman", 1, "constitution", 1);
    public static final DeferredItem<Item> HUNTERS_TALISMAN_II = talisman("hunters_talisman_ii", 2, "constitution", 2);
    public static final List<DeferredItem<Item>> TALISMANS = List.of(HUNTERS_TALISMAN, HUNTERS_TALISMAN_II,
            talisman("lookouts_talisman", 1, "weak_point", 1), talisman("lookouts_talisman_ii", 2, "weak_point", 2),
            talisman("bulwark_talisman", 1, "guard", 1), talisman("bulwark_talisman_ii", 2, "guard", 2),
            talisman("serene_talisman", 1, "quiet_strength", 1), talisman("serene_talisman_ii", 2, "quiet_strength", 2));

    private Talismans() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(Talismans::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            TALISMANS.forEach(event::accept);
        }
    }

    private static DeferredItem<Item> talisman(String name, int rarity, String skill, int levels) {
        return HunterItems.talisman(ITEMS, name, rarity, Wyverncraft.id(skill), levels);
    }
}
