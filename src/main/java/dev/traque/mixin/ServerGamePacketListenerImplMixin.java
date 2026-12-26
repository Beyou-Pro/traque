package dev.traque.mixin;

import dev.traque.equipment.WeaponSlot;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the creative screen reach the weapon slot. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    private static final String ON_SERVER_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread("
            + "Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", cancellable = true, at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
    private void traque$creativeWeaponSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo info) {
        WeaponSlot slot = WeaponSlot.in(player.inventoryMenu);
        if (slot == null || packet.slotNum() != slot.index) {
            return;
        }
        ItemStack stack = packet.itemStack();
        if (player.gameMode.isCreative() && (stack.isEmpty()
                || slot.mayPlace(stack) && stack.getCount() == 1 && stack.isItemEnabled(player.level().enabledFeatures()))) {
            slot.setByPlayer(stack);
            player.inventoryMenu.broadcastChanges();
        } else {
            player.inventoryMenu.sendAllDataToRemote();
        }
        info.cancel();
    }
}
