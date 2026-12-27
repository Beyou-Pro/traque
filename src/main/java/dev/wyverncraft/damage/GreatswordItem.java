package dev.wyverncraft.damage;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A weapon that is worn in its own slot, never used from the hand. */
public final class GreatswordItem extends Item {
    public GreatswordItem(Properties properties) {
        super(properties);
    }

    /** Losing a point must not lower the weapon and raise it again in the first person. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }
}
