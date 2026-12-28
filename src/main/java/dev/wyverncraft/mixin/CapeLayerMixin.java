package dev.wyverncraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.client.ArmourModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The cape of the account would come through the cloak of an armour. */
@Mixin(CapeLayer.class)
abstract class CapeLayerMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void wyverncraft$oneCloak(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount,
                                      float partialTick, float age, float yaw, float pitch, CallbackInfo info) {
        if (ArmourModel.hasCloak(player.getItemBySlot(EquipmentSlot.CHEST))) {
            info.cancel();
        }
    }
}
