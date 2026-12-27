package dev.wyverncraft.equipment;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Shows a piece of {@link OldArmour} that waits for some room. It can only be taken, and is not there once empty. */
public final class WaitingSlot extends Slot {
    /** On the survival screen, a panel right of the inventory. */
    public static final int PANEL_X = 176, PANEL_Y = 0, PANEL_BORDER = 7, SIZE = 18;

    public WaitingSlot(Equipment equipment, int index) {
        super(equipment, Equipment.WAITING + index, PANEL_X + PANEL_BORDER + 1, PANEL_Y + PANEL_BORDER + 1 + index * SIZE);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isActive() {
        return hasItem();
    }
}
