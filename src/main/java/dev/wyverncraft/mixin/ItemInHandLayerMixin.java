package dev.wyverncraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.wyverncraft.client.ShownHands;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Third person: the equipped weapon in the hands. No event lets another item be drawn there. */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";

    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack wyverncraft$mainHand(ItemStack held, @Local(argsOnly = true) LivingEntity holder) {
        return ShownHands.of(holder, InteractionHand.MAIN_HAND, held);
    }

    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack wyverncraft$offHand(ItemStack held, @Local(argsOnly = true) LivingEntity holder) {
        return ShownHands.of(holder, InteractionHand.OFF_HAND, held);
    }
}
