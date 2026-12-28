package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.WhetstoneItem;
import dev.wyverncraft.vitals.SupplyItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** What a hunter takes along: the whetstone, the rations, the potions and the meals. */
public final class Supplies {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final DeferredItem<Item> WHETSTONE =
            ITEMS.registerItem("whetstone", properties -> new WhetstoneItem(properties.stacksTo(1)));

    public static final DeferredItem<Item> HUNTING_RATION = ITEMS.registerItem("hunting_ration", SupplyItem::ration);
    public static final DeferredItem<Item> HUNTING_POTION =
            ITEMS.registerItem("hunting_potion", properties -> SupplyItem.potion(properties.stacksTo(10), 35));
    public static final DeferredItem<Item> CAMP_MEAL =
            ITEMS.registerItem("camp_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 50));
    public static final DeferredItem<Item> HEARTY_MEAL =
            ITEMS.registerItem("hearty_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 70));
    public static final List<DeferredItem<Item>> SUPPLIES = List.of(HUNTING_RATION, HUNTING_POTION, CAMP_MEAL, HEARTY_MEAL);

    private Supplies() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(Supplies::fillCreativeTab);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(WHETSTONE);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            SUPPLIES.forEach(event::accept);
        }
    }
}
