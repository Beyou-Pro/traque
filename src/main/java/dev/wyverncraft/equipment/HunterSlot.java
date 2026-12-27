package dev.wyverncraft.equipment;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A slot of the equipment, in the player's inventory. */
public final class HunterSlot extends Slot {
    /** On the survival screen, the panel of the armour stands right of the inventory. */
    public static final int PANEL_X = 176, PANEL_Y = 0, PANEL_BORDER = 7, SIZE = 18;
    private static final int WEAPON_X = 77, WEAPON_Y = 44;

    public final Place place;
    private final Equipment equipment;

    public HunterSlot(Equipment equipment, Place place) {
        super(equipment, place.ordinal(), x(place), y(place));
        this.equipment = equipment;
        this.place = place;
    }

    /** The weapon goes above the off hand, the armour in a column from head to toe. */
    private static int x(Place place) {
        return place == Place.WEAPON ? WEAPON_X : PANEL_X + PANEL_BORDER + 1;
    }

    private static int y(Place place) {
        return place == Place.WEAPON ? WEAPON_Y : PANEL_Y + PANEL_BORDER + 1 + (place.ordinal() - 1) * SIZE;
    }

    /** Null in the menus of chests and other blocks. */
    public static HunterSlot in(AbstractContainerMenu menu, Place place) {
        for (Slot slot : menu.slots) {
            if (slot instanceof HunterSlot ours && ours.place == place) {
                return ours;
            }
        }
        return null;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return place.accepts(stack);
    }

    /** Not the weapon while it is out: that would be a way around the time it takes to sheathe. */
    @Override
    public boolean mayPickup(Player player) {
        return place != Place.WEAPON || !Equipment.isHotbarLocked(player);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setByPlayer(ItemStack stack, ItemStack before) {
        if (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(stack, before)) {
            equipment.playSound(place);
        }
        super.setByPlayer(stack, before);
    }

    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
        return Pair.of(InventoryMenu.BLOCK_ATLAS, place.outline);
    }
}
