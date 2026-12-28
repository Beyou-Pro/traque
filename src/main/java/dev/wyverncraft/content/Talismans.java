package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Our talismans. */
public final class Talismans {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final DeferredItem<Item> HUNTERS_TALISMAN = talisman("hunters_talisman", 1, Map.of(OwnSkills.CONSTITUTION, 1));
    public static final DeferredItem<Item> HUNTERS_TALISMAN_II = talisman("hunters_talisman_ii", 2, Map.of(OwnSkills.CONSTITUTION, 2));
    public static final List<DeferredItem<Item>> TALISMANS = List.of(HUNTERS_TALISMAN, HUNTERS_TALISMAN_II,
            talisman("lookouts_talisman", 1, Map.of(OwnSkills.WEAK_POINT, 1)), talisman("lookouts_talisman_ii", 2, Map.of(OwnSkills.WEAK_POINT, 2)),
            talisman("bulwark_talisman", 1, Map.of(OwnSkills.GUARD, 1)), talisman("bulwark_talisman_ii", 2, Map.of(OwnSkills.GUARD, 2)),
            talisman("serene_talisman", 1, Map.of(OwnSkills.QUIET_STRENGTH, 1)), talisman("serene_talisman_ii", 2, Map.of(OwnSkills.QUIET_STRENGTH, 2)));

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

    private static DeferredItem<Item> talisman(String name, int rarity, Map<String, Integer> skills) {
        return ITEMS.registerItem(name, properties -> new Item(properties.stacksTo(1)
                .component(Armour.PIECE, new ArmourPiece(0, Map.of(), skills, Optional.empty())).component(Armour.RARITY, rarity)));
    }
}
