package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.admin.AdminSword;
import dev.wyverncraft.api.HunterTabs;
import dev.wyverncraft.content.HunterArmour;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Where the creative inventory shows our items. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CreativeTabGameTests {
    private static boolean ours(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Wyverncraft.ID);
    }

    /** An item that nobody put in a tab cannot be found, and says nothing. */
    @GameTest(template = "room")
    public static void eachItemIsInOneOfOurTabsOnly(GameTestHelper helper) {
        CreativeModeTabs.tryRebuildTabContents(helper.getLevel().enabledFeatures(), true, helper.getLevel().registryAccess());
        var ours = List.of(HunterTabs.WEAPONS, HunterTabs.ARMOUR, HunterTabs.ITEMS, HunterTabs.LOOT, HunterTabs.JEWELS, HunterTabs.EGGS);
        for (var item : BuiltInRegistries.ITEM) {
            var name = BuiltInRegistries.ITEM.getKey(item);
            if (!ours(item) || item == HunterArmour.WAYFARER_GLOVES.get()) {
                continue;
            }
            var tabs = BuiltInRegistries.CREATIVE_MODE_TAB.entrySet().stream().filter(tab -> tab.getValue().getType() == CreativeModeTab.Type.CATEGORY)
                    .filter(tab -> tab.getValue().getDisplayItems().stream().anyMatch(stack -> stack.is(item))).map(tab -> tab.getKey()).toList();
            helper.assertTrue(tabs.size() == 1 && ours.contains(tabs.getFirst()), name + " is in " + tabs);
        }
        var weapons = BuiltInRegistries.CREATIVE_MODE_TAB.get(HunterTabs.WEAPONS).getDisplayItems();
        helper.assertTrue(weapons.stream().anyMatch(stack -> stack.is(AdminSword.ITEM)), "the admin sword is among the weapons");
        for (var item : BuiltInRegistries.ITEM) {
            boolean shown = BuiltInRegistries.CREATIVE_MODE_TAB.get(HunterTabs.EGGS).getDisplayItems().stream().anyMatch(stack -> stack.is(item));
            helper.assertTrue(!ours(item) || shown == item instanceof SpawnEggItem, BuiltInRegistries.ITEM.getKey(item) + " among the eggs: " + shown);
        }
        helper.succeed();
    }
}
