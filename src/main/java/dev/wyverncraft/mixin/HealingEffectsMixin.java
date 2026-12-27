package dev.wyverncraft.mixin;

import dev.wyverncraft.vitals.Health;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The potions of the game heal players for the same share of their health as before. */
@Mixin(targets = {"net.minecraft.world.effect.HealOrHarmMobEffect", "net.minecraft.world.effect.RegenerationMobEffect"})
abstract class HealingEffectsMixin {
    @Redirect(method = {"applyEffectTick", "applyInstantenousEffect"}, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void wyverncraft$scale(LivingEntity creature, float amount) {
        creature.heal(Health.scale(creature, amount));
    }
}
