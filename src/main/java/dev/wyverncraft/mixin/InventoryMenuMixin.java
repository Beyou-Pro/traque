package dev.wyverncraft.mixin;

import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.WeaponSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the weapon slot after those of the game, and sends weapons there on a shift-click, as armour goes to its own. */
@Mixin(InventoryMenu.class)
abstract class InventoryMenuMixin extends AbstractContainerMenu {
    private InventoryMenuMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void wyverncraft$addWeaponSlot(Inventory inventory, boolean active, Player owner, CallbackInfo info) {
        addSlot(new WeaponSlot(Equipment.of(owner)));
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void wyverncraft$equipWeapon(Player player, int index, CallbackInfoReturnable<ItemStack> result) {
        Slot from = slots.get(index), to = WeaponSlot.in(this);
        if (index < InventoryMenu.INV_SLOT_START || index > InventoryMenu.SHIELD_SLOT || to == null || to.hasItem() || !to.mayPlace(from.getItem())) {
            return;
        }
        ItemStack stack = from.getItem(), before = stack.copy();
        if (moveItemStackTo(stack, to.index, to.index + 1, false)) {
            from.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack, before);
            from.onTake(player, stack);
            // What is left of a stack stays where it was.
            result.setReturnValue(stack.isEmpty() ? before : ItemStack.EMPTY);
        }
    }
}
