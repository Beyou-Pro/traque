package dev.traque.mixin;

import dev.traque.damage.Weapons;
import dev.traque.equipment.Equipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While the weapon is out, the main hand holds it, for the game and for every other mod: its enchantments work, and nothing of
 * the hotbar item does.
 */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void traque$holdWeapon(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> result) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND && Equipment.isHotbarLocked(player)) {
            result.setReturnValue(Equipment.weapon(player));
        }
    }

    /** Whoever reads the hand, changes the item and puts it back must not create a second weapon in the hotbar. */
    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void traque$replaceWeapon(EquipmentSlot slot, ItemStack stack, CallbackInfo info) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND && Equipment.isHotbarLocked(player) && (stack.isEmpty() || Weapons.isGreatsword(stack))) {
            Equipment.of(player).setItem(0, stack);
            info.cancel();
        }
    }
}
