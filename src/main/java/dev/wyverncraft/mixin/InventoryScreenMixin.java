package dev.wyverncraft.mixin;

import dev.wyverncraft.client.HunterSlotFrames;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The panel of the armour that waits belongs to the inventory: a click beside a slot must not throw the carried item on the ground. */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin {
    @Inject(method = "hasClickedOutside", at = @At("RETURN"), cancellable = true)
    private void wyverncraft$keepOnPanel(double mouseX, double mouseY, int left, int top, int button, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && HunterSlotFrames.isOnPanel(mouseX, mouseY, left, top)) {
            result.setReturnValue(false);
        }
    }
}
