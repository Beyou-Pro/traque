package dev.wyverncraft.client.forge;

import dev.wyverncraft.forge.rules.ForgeCategory;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The catalogue is made again when something changed, and only then. */
class BasisTest {
    private final ItemStack iron = new ItemStack(Items.IRON_INGOT, 3), sword = new ItemStack(Items.IRON_SWORD);
    private final List<ItemStack> held = List.of(iron, sword);
    private final Map<ResourceLocation, Component> locked = Map.of(ResourceLocation.parse("a:b"), Component.literal("The End?"));

    private Basis basis(ForgeTab tab, String searched, boolean onlyReady, int recipes) {
        return new Basis(tab, searched, onlyReady, locked, recipes, held);
    }

    @Test
    void nothingChanged() {
        assertTrue(basis(ForgeTab.ARMOUR, "ember", true, 1).isSame(basis(ForgeTab.ARMOUR, "ember", true, 1).kept()));
    }

    @Test
    void whatThePlayerAsksFor() {
        Basis before = basis(ForgeTab.ARMOUR, "ember", true, 1).kept();
        assertFalse(before.isSame(null), "the first time");
        assertFalse(basis(ForgeTab.WEAPONS, "ember", true, 1).isSame(before), "tab");
        assertFalse(basis(ForgeTab.ARMOUR, "embe", true, 1).isSame(before), "search");
        assertFalse(basis(ForgeTab.ARMOUR, "ember", false, 1).isSame(before), "only what is ready");
    }

    @Test
    void whatTheServerSends() {
        Basis before = basis(ForgeTab.ARMOUR, "", false, 1).kept();
        assertFalse(basis(ForgeTab.ARMOUR, "", false, 2).isSame(before), "recipes");
        assertFalse(new Basis(ForgeTab.ARMOUR, "", false, Map.of(), 1, held).isSame(before), "locks");
    }

    /** The game changes the stacks of the inventory in place. */
    @Test
    void whatThePlayerHas() {
        for (Runnable change : List.<Runnable>of(() -> iron.shrink(1), () -> sword.setDamageValue(5),
                () -> sword.set(DataComponents.CUSTOM_NAME, Component.literal("Mine")), () -> iron.setCount(0))) {
            Basis before = basis(ForgeTab.ARMOUR, "", false, 1).kept();
            change.run();
            assertFalse(basis(ForgeTab.ARMOUR, "", false, 1).isSame(before));
        }
    }

    @Test
    void eachCategoryHasItsTab() {
        for (ForgeCategory category : ForgeCategory.values()) assertEquals(category, ForgeTab.of(category).category);
    }
}
