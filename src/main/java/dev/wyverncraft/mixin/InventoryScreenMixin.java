package dev.wyverncraft.mixin;

import dev.wyverncraft.client.HunterSlotFrames;
import dev.wyverncraft.client.InventoryPanels;
import dev.wyverncraft.client.hunt.RankStrip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The panels around it and the strip of the rank belong to the inventory: a click beside a slot must not throw the carried item on the ground. */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin {
    @Inject(method = "hasClickedOutside", at = @At("RETURN"), cancellable = true)
    private void wyverncraft$keepOnPanel(double mouseX, double mouseY, int left, int top, int button, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && (HunterSlotFrames.isOnPanel(mouseX, mouseY, left, top)
                || RankStrip.isOn((InventoryScreen) (Object) this, mouseX, mouseY) || InventoryPanels.isOn((InventoryScreen) (Object) this, mouseX, mouseY))) {
            result.setReturnValue(false);
        }
    }
}
