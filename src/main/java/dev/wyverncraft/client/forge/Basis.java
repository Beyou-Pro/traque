package dev.wyverncraft.client.forge;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * All that the rows of the catalogue are made from. Making them looks at every recipe and at how it could be paid, so it is only done again once one
 * of these is different.
 *
 * @param recipes counts how many times they were read
 * @param held    what the player has, in the order of the slots
 */
record Basis(ForgeTab tab, String searched, boolean onlyReady, Map<ResourceLocation, Component> locked, int recipes, List<ItemStack> held) {
    /** The game changes the stacks in place: what is kept has to be a copy. */
    Basis kept() {
        return new Basis(tab, searched, onlyReady, locked, recipes, held.stream().map(ItemStack::copy).toList());
    }

    boolean isSame(Basis other) {
        return other != null && tab == other.tab && searched.equals(other.searched) && onlyReady == other.onlyReady && locked.equals(other.locked)
                && recipes == other.recipes && ItemStack.listMatches(held, other.held);
    }
}
