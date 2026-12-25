package dev.traque.combat;

import dev.traque.Traque;
import dev.traque.combat.rules.CombatRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/** What the shoulder of the tackle does to incoming blows. Server side. */
@EventBusSubscriber(modid = Traque.ID)
final class Guards {
    private Guards() {}

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CombatRules.isBraced(Combat.get(player))
                && isBlow(event.getSource()) && Combat.canFight(player)) {
            event.setAmount(event.getAmount() * CombatRules.BRACED_DAMAGE);
        }
    }

    /** Something that comes from somewhere and that a shield could stop. */
    private static boolean isBlow(DamageSource source) {
        return source.getSourcePosition() != null && !source.is(DamageTypeTags.BYPASSES_SHIELD);
    }

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CombatRules.isBraced(Combat.get(player))) {
            event.setCanceled(true);
        }
    }

    /** Explosions push by themselves. */
    @SubscribeEvent
    static void onExplosion(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player && CombatRules.isBraced(Combat.get(player))) {
            event.setKnockbackVelocity(Vec3.ZERO);
        }
    }
}
