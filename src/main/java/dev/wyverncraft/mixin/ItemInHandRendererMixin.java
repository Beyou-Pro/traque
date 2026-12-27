package dev.wyverncraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.wyverncraft.client.ShownHands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: the equipped weapon in the hands. The event for hands can hide an item, not draw another one. */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private float oOffHandHeight;
    @Unique private boolean wyverncraft$weaponWasOut;

    /** Drawing and sheathing have their own motion: the hands do not go down to change items. */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$changeAtOnce(CallbackInfo info) {
        var player = Minecraft.getInstance().player;
        boolean out = ShownHands.isWeaponOut(player) && !player.isHandsBusy();
        if (out || wyverncraft$weaponWasOut) {
            mainHandItem = ShownHands.of(player, InteractionHand.MAIN_HAND, player.getMainHandItem());
            offHandItem = ShownHands.of(player, InteractionHand.OFF_HAND, player.getOffhandItem());
            mainHandHeight = oMainHandHeight = offHandHeight = oOffHandHeight = 1;
            info.cancel();
        }
        wyverncraft$weaponWasOut = out;
    }

    @ModifyExpressionValue(method = {"tick", "evaluateWhichHandsToRender"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack wyverncraft$mainHand(ItemStack held) {
        return ShownHands.of(Minecraft.getInstance().player, InteractionHand.MAIN_HAND, held);
    }

    @ModifyExpressionValue(method = {"tick", "evaluateWhichHandsToRender"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack wyverncraft$offHand(ItemStack held) {
        return ShownHands.of(Minecraft.getInstance().player, InteractionHand.OFF_HAND, held);
    }
}
