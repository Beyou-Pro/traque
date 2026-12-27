package dev.wyverncraft.mixin;

import dev.wyverncraft.vitals.Health;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Absorption gives players the same share of their health as before. */
@Mixin(targets = "net.minecraft.world.effect.AbsorptionMobEffect")
abstract class AbsorptionEffectMixin {
    @Inject(method = "onEffectStarted", at = @At("TAIL"))
    private void wyverncraft$scale(LivingEntity creature, int amplifier, CallbackInfo info) {
        creature.setAbsorptionAmount(Math.max(creature.getAbsorptionAmount(), Health.scale(creature, 4 * (1 + amplifier))));
    }
}
