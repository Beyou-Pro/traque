package dev.wyverncraft.mixin;

import dev.wyverncraft.ailment.Ailments;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A stunned creature decides nothing. The game can only take its decisions away for good. */
@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$staysStill(CallbackInfo info) {
        Mob mob = (Mob) (Object) this;
        if (Ailments.isStill(mob)) {
            Ailments.hold(mob);
            info.cancel();
        }
    }
}
