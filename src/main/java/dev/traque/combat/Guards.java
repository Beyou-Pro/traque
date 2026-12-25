package dev.traque.combat;

import dev.traque.Traque;
import dev.traque.combat.rules.CombatRules;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import dev.traque.net.GuardHit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the raised weapon and the shoulder of the tackle do to incoming blows. Server side. */
@EventBusSubscriber(modid = Traque.ID)
final class Guards {
    /** Like the pause the game gives after any damage: without it, a slime would empty the stamina in a second. */
    private static final int PAID_TICKS = 10;
    private static final double PUSH = 0.2;
    private static final double FRONT = Math.cos(Math.toRadians(CombatRules.GUARD_HALF_ANGLE));

    private Guards() {}

    /** Last, so that blows cancelled or softened by others cost what they are really worth. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CombatState state = Combat.get(player);
        DamageSource source = event.getSource();
        if (state.stance() != Stance.GUARDING && !CombatRules.isBraced(state) || !isBlow(source) || !Combat.canFight(player)) {
            return;
        }
        if (state.stance() != Stance.GUARDING) {
            event.setAmount(event.getAmount() * CombatRules.BRACED_DAMAGE);
        } else if (event.getAmount() >= 0 && isInFront(player, source.getSourcePosition())
                && holds(player, state, event.getAmount(), source.getSourcePosition())) {
            event.setCanceled(true);
        }
    }

    /** Something that comes from somewhere and that a shield could stop. */
    private static boolean isBlow(DamageSource source) {
        return source.getSourcePosition() != null && !source.is(DamageTypeTags.BYPASSES_SHIELD);
    }

    private static boolean isInFront(ServerPlayer player, Vec3 from) {
        double x = from.x - player.getX(), z = from.z - player.getZ();
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double length = Math.sqrt(x * x + z * z);
        return length > 1e-4 && -Math.sin(yaw) * x + Math.cos(yaw) * z >= length * FRONT;
    }

    private static boolean holds(ServerPlayer player, CombatState state, float damage, Vec3 from) {
        Swing guard = player.getData(Traque.SWING);
        boolean paid = guard.blocked() > 0 && state.ticks() - guard.blockedAt() < PAID_TICKS;
        if (paid && damage <= guard.blocked()) {
            return true;
        }
        var block = CombatRules.block(state, paid ? damage - guard.blocked() : damage);
        Combat.enter(player, block.state());
        if (!block.held()) {
            Combat.broadcast(player);
            SwingEffects.guardBroken(player);
            return false;
        }
        player.setData(Traque.SWING, guard.withBlock(state.ticks(), damage));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GuardHit(player.getId(), block.state()));
        SwingEffects.guard(player, block.perfect());
        if (!block.perfect()) {
            Vec3 away = new Vec3(player.getX() - from.x, 0, player.getZ() - from.z).normalize().scale(PUSH);
            player.setDeltaMovement(away.x, player.getDeltaMovement().y, away.z);
            // Sends the push to the client, which moves its own player.
            player.hurtMarked = true;
        }
        return true;
    }

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CombatRules.isBraced(Combat.get(player))) {
            event.setCanceled(true);
        }
    }

    /** Explosions push by themselves, even when their damage was stopped. */
    @SubscribeEvent
    static void onExplosion(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player) {
            CombatState state = Combat.get(player);
            if (CombatRules.isBraced(state)
                    || state.stance() == Stance.GUARDING && isInFront(player, event.getExplosion().center())) {
                event.setKnockbackVelocity(Vec3.ZERO);
            }
        }
    }
}
