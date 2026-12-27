package dev.wyverncraft.mixin;

import dev.wyverncraft.client.WeaponSlotFrame;
import dev.wyverncraft.equipment.WeaponSlot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The creative inventory places the slots by their number, and puts the ones it does not know over the hotbar. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin {
    private static final String WRAPPER =
            "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;"
                    + "<init>(Lnet/minecraft/world/inventory/Slot;III)V";

    @ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAPPER), index = 2)
    private int wyverncraft$weaponSlotX(Slot slot, int index, int x, int y) {
        return slot instanceof WeaponSlot ? WeaponSlotFrame.CREATIVE_X : x;
    }

    @ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAPPER), index = 3)
    private int wyverncraft$weaponSlotY(Slot slot, int index, int x, int y) {
        return slot instanceof WeaponSlot ? WeaponSlotFrame.CREATIVE_Y : y;
    }
}
