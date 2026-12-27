package dev.wyverncraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    /** The blow that the present invulnerability follows. */
    @Accessor("lastHurt")
    float wyverncraft$lastHurt();
}
