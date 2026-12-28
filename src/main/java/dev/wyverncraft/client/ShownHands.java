package dev.wyverncraft.client;

import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.hub.social.ArmWrestling;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What the hands of a hunter look like they hold. The items really in them stay in the inventory, untouched. */
public final class ShownHands {
    private ShownHands() {}

    /** @param held what the game would draw in this hand */
    public static ItemStack of(LivingEntity holder, InteractionHand hand, ItemStack held) {
        if (!(holder instanceof AbstractClientPlayer player)) {
            return held;
        }
        if (ArmWrestling.isHeld(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack weapon = Equipment.weapon(player);
        if (weapon.isEmpty()) {
            return held;
        }
        if (!ClientCombat.isOnBack(player)) {
            // The other hand is on the grip too.
            return hand == InteractionHand.MAIN_HAND ? weapon : ItemStack.EMPTY;
        }
        return Sharpening.isSharpening(player) && hand != player.getUsedItemHand() ? weapon : held;
    }

    public static boolean isWeaponOut(AbstractClientPlayer player) {
        return !ClientCombat.isOnBack(player) && !Equipment.weapon(player).isEmpty();
    }

    static boolean isWeaponOnBack(AbstractClientPlayer player) {
        return ClientCombat.isOnBack(player) && !Sharpening.isSharpening(player) && !Equipment.weapon(player).isEmpty();
    }
}
