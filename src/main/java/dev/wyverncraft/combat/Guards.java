package dev.wyverncraft.combat;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.GuardReaction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.net.GuardHit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the raised weapon and the shoulder of the tackle do to incoming blows. Server side. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Guards {
    /** Like the pause the game gives after any damage: without it, a slime would empty the stamina in a second. */
    private static final int PAID_TICKS = 10;
    private static final double PUSH = 0.2, STRONG_PUSH = 2 * PUSH;
    private static final double FRONT = Math.cos(Math.toRadians(CombatRules.GUARD_HALF_ANGLE));

    private Guards() {}

    /**
     * The part of a blow that goes through the guard or the shoulder, 1 without them. What stops it is paid here, so this is asked
     * once for each blow.
     */
    public static float through(ServerPlayer player, DamageSource source, HarmProfile harm) {
        CombatState state = Combat.get(player);
        if (!isBlow(source, harm) || !Combat.canFight(player)) {
            return 1;
        }
        return CombatRules.isBraced(state) ? CombatRules.BRACED_DAMAGE
                : state.stance() == Stance.GUARDING && isInFront(player, source.getSourcePosition()) ? guard(player, state, source, harm) : 1;
    }

    /** Something that comes from somewhere and that a weapon could stop. */
    private static boolean isBlow(DamageSource source, HarmProfile harm) {
        return source.getSourcePosition() != null && harm.blocking() == HarmProfile.Blocking.ORDINARY;
    }

    private static boolean isInFront(ServerPlayer player, Vec3 from) {
        double x = from.x - player.getX(), z = from.z - player.getZ();
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double length = Math.sqrt(x * x + z * z);
        return length > 1e-4 && -Math.sin(yaw) * x + Math.cos(yaw) * z >= length * FRONT;
    }

    private static float guard(ServerPlayer player, CombatState state, DamageSource source, HarmProfile harm) {
        Swing guard = player.getData(Wyverncraft.SWING);
        GuardReaction reaction = Weapons.guard(Equipment.weapon(player)).against(harm.impact());
        GuardReaction paid = guard.blocked() != null && state.ticks() - guard.blockedAt() < PAID_TICKS ? guard.blocked() : null;
        if (paid != null && reaction.compareTo(paid) <= 0) {
            return (CombatRules.isPerfect(guard.blockedAt()) ? reaction.perfected(harm.firm()) : reaction).through;
        }
        GuardReaction felt = CombatRules.isPerfect(state.ticks()) ? reaction.perfected(harm.firm()) : reaction;
        var block = CombatRules.block(state, Math.max(0, felt.cost - (paid == null ? 0 : paid.cost)));
        Combat.enter(player, block.state());
        if (!block.held()) {
            Combat.broadcast(player);
            SwingEffects.guardBroken(player);
            return 1;
        }
        player.setData(Wyverncraft.SWING, guard.withBlock(state.ticks(), reaction));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GuardHit(player.getId(), block.state()));
        SwingEffects.guard(player, block.perfect());
        if (!block.perfect()) {
            Vec3 from = source.getSourcePosition();
            Vec3 away = new Vec3(player.getX() - from.x, 0, player.getZ() - from.z).normalize()
                    .scale(felt == GuardReaction.STRONG ? STRONG_PUSH : PUSH);
            player.setDeltaMovement(away.x, player.getDeltaMovement().y, away.z);
            // Sends the push to the client, which moves its own player.
            player.hurtMarked = true;
        }
        return felt.through;
    }

    /** Whether the guard still up or the shoulder took a blow from there: no knockdown then. */
    static boolean withstands(ServerPlayer player, CombatState state, DamageSource source) {
        return isBlow(source, HarmProfiles.of(source))
                && (CombatRules.isBraced(state) || state.stance() == Stance.GUARDING && isInFront(player, source.getSourcePosition()));
    }

    /** The shoulder, the guard and the throw have their own push. The ratios point towards the attacker. */
    private static boolean isSteady(ServerPlayer player, double x, double z) {
        CombatState state = Combat.get(player);
        return state.stance() == Stance.DOWNED || CombatRules.isBraced(state)
                || state.stance() == Stance.GUARDING && isInFront(player, player.position().add(x, 0, z));
    }

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isSteady(player, event.getRatioX(), event.getRatioZ())) {
            event.setCanceled(true);
        }
    }

    /** Explosions push by themselves, even when their damage was stopped. */
    @SubscribeEvent
    static void onExplosion(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player) {
            CombatState state = Combat.get(player);
            if (state.stance() == Stance.DOWNED || CombatRules.isBraced(state)
                    || state.stance() == Stance.GUARDING && isInFront(player, event.getExplosion().center())) {
                event.setKnockbackVelocity(Vec3.ZERO);
            }
        }
    }
}
