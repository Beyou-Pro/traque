package dev.wyverncraft.mixin;

import dev.wyverncraft.harm.rules.HarmProfile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Food is for travelling: it no longer heals. Hunger still hurts, down to the same share of the health. */
@Mixin(FoodData.class)
abstract class FoodDataMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isHurt()Z"))
    private boolean wyverncraft$neverHeal(Player player) {
        return false;
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"))
    private float wyverncraft$healthOutOfTwenty(Player player) {
        return player.getHealth() / HarmProfile.VANILLA_SCALE;
    }
}
