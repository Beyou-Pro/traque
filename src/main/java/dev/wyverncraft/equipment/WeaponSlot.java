package dev.wyverncraft.equipment;

import com.mojang.datafixers.util.Pair;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Weapons;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The weapon slot of the player's inventory. */
public final class WeaponSlot extends Slot {
    /** On the survival screen: above the off hand. */
    public static final int X = 77, Y = 44;
    private static final ResourceLocation EMPTY = Wyverncraft.id("item/empty_slot_greatsword");

    private final Equipment equipment;

    public WeaponSlot(Equipment equipment) {
        super(equipment, 0, X, Y);
        this.equipment = equipment;
    }

    /** Null in the menus of chests and other blocks. */
    public static WeaponSlot in(AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot instanceof WeaponSlot weapon) {
                return weapon;
            }
        }
        return null;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return Weapons.isGreatsword(stack);
    }

    /** Not while it is out: that would be a way around the time it takes to sheathe. */
    @Override
    public boolean mayPickup(Player player) {
        return !Equipment.isHotbarLocked(player);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setByPlayer(ItemStack stack, ItemStack before) {
        if (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(stack, before)) {
            equipment.playSound();
        }
        super.setByPlayer(stack, before);
    }

    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
        return Pair.of(InventoryMenu.BLOCK_ATLAS, EMPTY);
    }
}
