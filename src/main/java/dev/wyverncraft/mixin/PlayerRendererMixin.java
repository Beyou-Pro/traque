package dev.wyverncraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.wyverncraft.client.ShownHands;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Arms follow what is seen in the hands: a loaded crossbow left in the hotbar must not raise them. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    @ModifyExpressionValue(method = "getArmPose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack wyverncraft$shownItem(ItemStack held, @Local(argsOnly = true) AbstractClientPlayer player,
                                              @Local(argsOnly = true) InteractionHand hand) {
        return ShownHands.of(player, hand, held);
    }
}
