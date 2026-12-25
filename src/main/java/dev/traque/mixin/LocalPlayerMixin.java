package dev.traque.mixin;

import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatRules;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No event exists to refuse a sprint before it starts. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void traque$noSprintWithWeaponOut(CallbackInfoReturnable<Boolean> result) {
        if (!CombatRules.canSprint(Combat.get((LocalPlayer) (Object) this))) {
            result.setReturnValue(false);
        }
    }
}
