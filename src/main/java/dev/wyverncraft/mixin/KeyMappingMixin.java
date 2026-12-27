package dev.wyverncraft.mixin;

import dev.wyverncraft.client.ClientCombat;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The controls screen compares keys even when their contexts differ, so it would show a conflict that is none. */
@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
    @Inject(method = "same", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$inventorySharesItsKey(KeyMapping other, CallbackInfoReturnable<Boolean> result) {
        if (ClientCombat.shareOneKey((KeyMapping) (Object) this, other)) {
            result.setReturnValue(false);
        }
    }
}
