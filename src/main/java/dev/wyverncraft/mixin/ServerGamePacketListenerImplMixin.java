package dev.wyverncraft.mixin;

import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.WeaponSlot;
import net.minecraft.network.protocol.game.ServerboundPickItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Refuses what would touch the hotbar while the weapon is out, and lets the creative screen reach the weapon slot. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    private static final String ON_SERVER_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread("
            + "Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleSetCarriedItem", cancellable = true, at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
    private void wyverncraft$keepSlot(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
        if (Equipment.isHotbarLocked(player)) {
            if (packet.getSlot() != player.getInventory().selected) {
                Equipment.sendSelectedSlot(player);
            }
            info.cancel();
        }
    }

    @Inject(method = "handlePickItem", cancellable = true, at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
    private void wyverncraft$noPick(ServerboundPickItemPacket packet, CallbackInfo info) {
        if (Equipment.isHotbarLocked(player)) {
            info.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", cancellable = true, at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
    private void wyverncraft$noSwapNorDrop(ServerboundPlayerActionPacket packet, CallbackInfo info) {
        boolean ofHotbar = switch (packet.getAction()) {
            case SWAP_ITEM_WITH_OFFHAND, DROP_ITEM, DROP_ALL_ITEMS -> true;
            default -> false;
        };
        if (ofHotbar && Equipment.isHotbarLocked(player)) {
            // The client has already taken the item away.
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }

    @Inject(method = "handleSetCreativeModeSlot", cancellable = true, at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
    private void wyverncraft$creativeWeaponSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo info) {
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
