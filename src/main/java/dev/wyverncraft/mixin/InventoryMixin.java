package dev.wyverncraft.mixin;

import dev.wyverncraft.equipment.Equipment;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** The clear command counts and takes what is in our slots too. */
@Mixin(Inventory.class)
abstract class InventoryMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "clearOrCountMatchingItems", at = @At("RETURN"), cancellable = true)
    private void wyverncraft$clearEquipment(Predicate<ItemStack> wanted, int most, Container crafting, CallbackInfoReturnable<Integer> result) {
        int found = result.getReturnValueI();
        result.setReturnValue(found + ContainerHelper.clearOrCountMatchingItems(Equipment.of(player), wanted, most - found, most == 0));
    }
}
