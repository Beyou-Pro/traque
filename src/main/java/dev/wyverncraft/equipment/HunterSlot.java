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
    /** On the survival screen they make a column with the off hand, right of the player. */
    private static final int X = 77;

    public final Place place;
    private final Equipment equipment;

    public HunterSlot(Equipment equipment, Place place) {
        super(equipment, place.ordinal(), X, y(place));
        this.equipment = equipment;
        this.place = place;
    }

    private static int y(Place place) {
        return switch (place) {
            case BELT -> 8;
            case TALISMAN -> 26;
            case WEAPON -> 44;
        };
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

    /**
     * Not the weapon while it is out: that would be a way around the time it takes to sheathe. Nor a cursed piece, as in the
     * armour slots of the game.
     */
    @Override
    public boolean mayPickup(Player player) {
        return !Equipment.isBound(player, getItem()) && (place != Place.WEAPON || !Equipment.isHotbarLocked(player));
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
