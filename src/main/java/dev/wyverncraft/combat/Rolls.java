package dev.wyverncraft.combat;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.net.RollRefused;
import dev.wyverncraft.net.RollRequest;
import dev.wyverncraft.net.RollStarted;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The roll. The server decides stamina and safety, the rolling client moves its own player. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Rolls {
    private static final double SPEED = 3.0 / CombatRules.ROLL_TICKS;

    private Rolls() {}

    /** The state after a roll starts, or the current one when it cannot. Same answer on both sides. */
    public static CombatState start(Player player) {
        CombatState state = Combat.get(player);
        boolean able = Combat.canFight(player) && player.onGround() && !player.isPassenger() && !player.isSleeping()
                && !player.isInWater() && !player.getAbilities().flying;
        return able ? CombatRules.tryStart(state, CombatAction.ROLL, Skills.handling(player), state.moves()) : state;
    }

    /** A clean unit vector, or null if the client sent anything else. */
    static Vec3 direction(float x, float z) {
        double length = Math.sqrt((double) x * x + (double) z * z);
        return Math.abs(length - 1) < 0.01 ? new Vec3(x / length, 0, z / length) : null;
    }

    /** Server side. Every request gets exactly one answer, the client counts on it. */
    public static void answer(ServerPlayer player, RollRequest request) {
        Vec3 direction = direction(request.x(), request.z());
        CombatState state = Combat.get(player);
        CombatState next = direction == null ? state : start(player);
        if (next == state) {
            PacketDistributor.sendToPlayer(player, new RollRefused(state));
            return;
        }
        player.setData(HunterData.ROLL_DIRECTION, direction);
        Combat.enter(player, next);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new RollStarted(player.getId(), (float) direction.x, (float) direction.z, next));
    }

    /** Moves a rolling player for one tick. Collisions and gravity stay the game's own. */
    public static void push(Player player) {
        CombatState state = Combat.get(player);
        if (state.stance() == Stance.ROLLING && Combat.canFight(player)) {
            Vec3 direction = player.getData(HunterData.ROLL_DIRECTION).scale(SPEED * state.handling().rollDistance());
            player.setDeltaMovement(direction.x, player.getDeltaMovement().y, direction.z);
        }
    }

    /** To call once for each attack of a hunt that would have hit this player without the safe part of a roll. Not of the way up from the ground. */
    public static void avoided(ServerPlayer player) {
        if (Combat.get(player).stance() == Stance.ROLLING) {
            Skills.dodged(player);
        }
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CombatRules.isInvulnerable(Combat.get(player))
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            // The attacks of the beasts do not come this far, see BeastBlows.
            if (event.getSource().getEntity() != null && event.getSource().getEntity() != player && HarmProfiles.of(event.getSource()).recoverable()) {
                avoided(player);
            }
        }
    }
}
