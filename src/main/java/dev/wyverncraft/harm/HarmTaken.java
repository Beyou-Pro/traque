package dev.wyverncraft.harm;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.combat.Guards;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.mixin.LivingEntityAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

import java.util.Set;

/**
 * Everything that hurts a player is counted here, once: scale, guard, defence and resistances. The game then does the rest on
 * that amount: invulnerability, absorption, totem, death and its author.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class HarmTaken {
    /** What the game does when the head is covered. The defence already counted it. */
    private static final float VANILLA_HELMET = 0.75f;

    private HarmTaken() {}

    /** Last, so that blows cancelled or softened by others are counted for what they are really worth. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DamageSource source = event.getSource();
        HarmProfile harm = HarmProfiles.of(source);
        Worn worn = Armour.worn(player);
        Set<Condition> active = Skills.now(player);
        float taken = Protection.taken(event.getAmount(), harm, 1, worn, active);
        // The game is about to refuse it: it costs the guard nothing either.
        if (!isTooSoon(player, source, taken)) {
            float through = Guards.through(player, source, harm);
            taken = Protection.taken(event.getAmount(), harm, through, worn, active);
            if (taken <= 0 && through < 1) {
                event.setCanceled(true);
                return;
            }
            // Drawn once for each blow of the hunt.
            if (harm.recoverable() && worn.happens(SkillParameter.SOFTENING, active, player.getRandom().nextFloat())) {
                taken *= worn.value(SkillParameter.SOFTENED, active);
            }
        }
        if (source.is(NeoForgeMod.POISON_DAMAGE)) {
            // Never kills. The game stops at one health, but takes one at a time.
            taken = Math.min(taken, Math.max(0, player.getHealth() - 1));
        }
        if (source.is(DamageTypeTags.DAMAGES_HELMET) && !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            taken /= VANILLA_HELMET;
        }
        // The damage of /kill is already the biggest number there is.
        event.setAmount(Math.min(taken, Float.MAX_VALUE));
        event.addReductionModifier(Reduction.ARMOR, (container, reduction) -> 0);
        event.addReductionModifier(Reduction.ENCHANTMENTS, (container, reduction) -> 0);
        event.addReductionModifier(Reduction.MOB_EFFECTS, (container, reduction) -> 0);
    }

    /** Just after another blow, only a stronger one counts. */
    private static boolean isTooSoon(ServerPlayer player, DamageSource source, float taken) {
        return player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)
                && taken <= ((LivingEntityAccessor) player).wyverncraft$lastHurt();
    }

    /** Shields have no profile yet. */
    @SubscribeEvent
    static void onShield(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            event.setBlocked(false);
        }
    }

    /** The armour of the game wears as if the blow were still on its own scale. */
    @SubscribeEvent
    static void onArmourWorn(ArmorHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            event.getArmorMap().forEach((slot, piece) ->
                    event.setNewDamage(slot, Math.max(1, piece.newDamage / HarmProfile.VANILLA_SCALE)));
        }
    }
}
