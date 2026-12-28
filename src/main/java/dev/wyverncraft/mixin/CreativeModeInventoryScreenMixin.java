package dev.wyverncraft.mixin;

import dev.wyverncraft.client.HunterSlotFrames;
import dev.wyverncraft.client.InventoryPanels;
import dev.wyverncraft.equipment.HunterSlot;
import dev.wyverncraft.equipment.WaitingSlot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The creative inventory places the slots by their number, and puts the ones it does not know over the hotbar. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin {
    private static final String WRAPPER =
            "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;"
                    + "<init>(Lnet/minecraft/world/inventory/Slot;III)V";
    /** Where the game puts the slots that it does not show here either. */
    private static final int OFF_SCREEN = -2000;

    @ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAPPER), index = 2)
    private int wyverncraft$slotX(Slot slot, int index, int x, int y) {
        return slot instanceof HunterSlot ours ? HunterSlotFrames.creativeX(ours.place) : slot instanceof WaitingSlot ? OFF_SCREEN : x;
    }

    @ModifyArg(method = "selectTab", at = @At(value = "INVOKE", target = WRAPPER), index = 3)
    private int wyverncraft$slotY(Slot slot, int index, int x, int y) {
        return slot instanceof HunterSlot ? HunterSlotFrames.CREATIVE_Y : y;
    }

    /** As in survival, a click on our panels must not throw the carried item. */
    @Inject(method = "hasClickedOutside", at = @At("RETURN"), cancellable = true)
    private void wyverncraft$keepOnPanel(double mouseX, double mouseY, int left, int top, int button, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && InventoryPanels.isOn((CreativeModeInventoryScreen) (Object) this, mouseX, mouseY)) {
            result.setReturnValue(false);
        }
    }
}
