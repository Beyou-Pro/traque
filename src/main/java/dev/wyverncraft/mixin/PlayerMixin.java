package dev.wyverncraft.mixin;

import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.OldArmour;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.vitals.Health;
import net.minecraft.nbt.CompoundTag;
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
 * the hotbar item does. Also moves the health and the armour of older saves to where they are now.
 */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$holdWeapon(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> result) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND && Equipment.isHotbarLocked(player)) {
            result.setReturnValue(Equipment.weapon(player));
        }
    }

    /** Whoever reads the hand, changes the item and puts it back must not create a second weapon in the hotbar. */
    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$replaceWeapon(EquipmentSlot slot, ItemStack stack, CallbackInfo info) {
        Player player = (Player) (Object) this;
        if (slot == EquipmentSlot.MAINHAND && Equipment.isHotbarLocked(player) && (stack.isEmpty() || WeaponFamilies.isWeapon(stack))) {
            Equipment.of(player).set(Place.WEAPON, stack);
            info.cancel();
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void wyverncraft$markHealthScale(CompoundTag tag, CallbackInfo info) {
        Health.write(tag);
    }

    /** Once the attributes, the health and the inventory are read. */
    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void wyverncraft$updateSave(CompoundTag tag, CallbackInfo info) {
        Player player = (Player) (Object) this;
        Health.read(player, tag);
        OldArmour.settle(player);
    }
}
