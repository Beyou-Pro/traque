package dev.wyverncraft.combat;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.combat.rules.CombatRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** What a player with the weapon out, or on the ground, cannot do. Runs on both sides; the server has the last word. */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class WeaponRestrictions {
    private WeaponRestrictions() {}

    /** Doors and chests stay usable with the weapon itself, which is what the main hand holds then. */
    private static boolean forbids(Player player, ItemStack used) {
        return Knockdowns.isDown(player) || handsBusy(player) && !used.isEmpty() && !WeaponFamilies.isWeapon(used);
    }

    private static boolean handsBusy(Player player) {
        return !CombatRules.canUseItems(Combat.get(player));
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (forbids(event.getEntity(), event.getItemStack())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (forbids(event.getEntity(), event.getItemStack())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (handsBusy(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseEntityPart(PlayerInteractEvent.EntityInteractSpecific event) {
        if (handsBusy(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        // Whoever draws in the middle of mining still has to give up on that block.
        if (handsBusy(event.getEntity()) && event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.ABORT) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onHitEntity(AttackEntityEvent event) {
        if (handsBusy(event.getEntity())) event.setCanceled(true);
    }
}
