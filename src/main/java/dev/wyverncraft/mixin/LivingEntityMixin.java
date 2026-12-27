package dev.wyverncraft.mixin;

import dev.wyverncraft.vitals.Remedies;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Skills change how long effects last. No event of the game lets them. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"),
            argsOnly = true)
    private MobEffectInstance wyverncraft$changeTime(MobEffectInstance effect) {
        return Remedies.felt((LivingEntity) (Object) this, effect);
    }
}
