package dev.wyverncraft.mixin;

import dev.wyverncraft.vitals.Remedies;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Some hunters eat and drink faster. The game asks here for the time left as well as for what it draws. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "getUseDuration", at = @At("RETURN"), cancellable = true)
    private void wyverncraft$eatFaster(LivingEntity user, CallbackInfoReturnable<Integer> ticks) {
        ticks.setReturnValue(Remedies.useTicks((ItemStack) (Object) this, user, ticks.getReturnValue()));
    }
}
