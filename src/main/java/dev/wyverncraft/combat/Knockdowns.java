package dev.wyverncraft.combat;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;

/** Heavy blows throw players to the ground. The server decides, the thrown client moves its own player. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Knockdowns {
    public static final TagKey<DamageType> HEAVY = TagKey.create(Registries.DAMAGE_TYPE, Wyverncraft.id("heavy"));
    /** Up, once: back on the ground about when the player lands. */
    private static final double HOP = 0.3;

    private Knockdowns() {}

    public static boolean isDown(Player player) {
        return Combat.get(player).stance() == Stance.DOWNED;
    }

    /** Once the damage has been taken, by the health or by the absorption. */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(HEAVY)
                && event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0
                && !player.isDeadOrDying()) {
            knockDown(player, event.getSource());
        }
    }

    /** Dead a moment ago, so not thrown yet. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(HEAVY)) {
            knockDown(player, event.getSource());
        }
    }

    private static void knockDown(ServerPlayer player, DamageSource source) {
        CombatState state = Combat.get(player);
        if (state.stance() == Stance.DOWNED || Guards.withstands(player, state, source) || player.isInWater()
                || player.isPassenger() || player.getAbilities().flying) {
            return;
        }
        Swings.face(player, yawTowards(player, source.getSourcePosition()));
        player.stopFallFlying();
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        Combat.enter(player, CombatRules.knockDown(state, Skills.handling(player)));
        Combat.broadcast(player);
        Skills.begin(player, Condition.COUNTER);
        SwingEffects.thrown(player);
        // The game sends this speed to the client. Without it, the push of the blow itself would come on top.
        Vec3 way = way(player).scale(CombatRules.thrown(0));
        player.setDeltaMovement(way.x, HOP, way.z);
        player.hurtMarked = true;
    }

    private static float yawTowards(Player player, Vec3 from) {
        double x = from == null ? 0 : from.x - player.getX(), z = from == null ? 0 : from.z - player.getZ();
        return x * x + z * z < 1e-6 ? player.getYRot() : (float) Math.toDegrees(Math.atan2(-x, z));
    }

    /** Backwards, away from the blow. */
    private static Vec3 way(Player player) {
        float yaw = player.getData(HunterData.SWING).yaw() * Mth.DEG_TO_RAD;
        return new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw));
    }

    /** Carries a thrown player away for one tick. Collisions and gravity stay the game's own. */
    public static void push(Player player) {
        CombatState state = Combat.get(player);
        double step = state.stance() == Stance.DOWNED ? CombatRules.thrown(state.ticks()) : 0;
        if (step > 0) {
            Vec3 way = way(player).scale(step);
            player.setDeltaMovement(way.x, player.getDeltaMovement().y, way.z);
        }
    }
}
