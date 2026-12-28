package dev.wyverncraft.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Grounds;
import dev.wyverncraft.hunt.Quarry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/** Around the hub, no monster appears nor stays, and nobody hurts another player. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class HubPeace {
    private static final int TICKS = 20;
    /** On a monster that somebody wanted here. */
    private static final String GUEST_TAG = Wyverncraft.ID + ":hub_guest";

    private HubPeace() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onSpawn(FinalizeSpawnEvent event) {
        // Those that a new chunk is made with come from another thread: sendAway takes care of them.
        if (event.getEntity() instanceof Enemy && event.getLevel() instanceof ServerLevel level && Hub.isInside(level, event.getX(), event.getZ())) {
            if (event.getSpawnType() == MobSpawnType.COMMAND || event.getSpawnType() == MobSpawnType.SPAWN_EGG) {
                event.getEntity().getPersistentData().putBoolean(GUEST_TAG, true);
            } else {
                event.setSpawnCancelled(true);
            }
        }
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % TICKS == 0) {
            sendAway(level);
        }
    }

    /** Those that came in from outside. A named one belongs to somebody, and a great beast walks home by itself. */
    public static void sendAway(ServerLevel level) {
        BlockPos middle = Hub.middle(level);
        if (middle == null) {
            return;
        }
        var around = new AABB(middle).inflate(Grounds.PEACE, 0, Grounds.PEACE).setMinY(level.getMinBuildHeight()).setMaxY(level.getMaxBuildHeight());
        level.getEntitiesOfClass(Mob.class, around, mob -> mob instanceof Enemy && !(mob instanceof Quarry) && !mob.hasCustomName()
                && !mob.getPersistentData().getBoolean(GUEST_TAG) && Hub.isInside(mob)).forEach(mob -> {
            level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 10, mob.getBbWidth() / 2, mob.getBbHeight() / 4, mob.getBbWidth() / 2, 0.02);
            mob.discard();
        });
    }

    /** Before anything else counts the blow. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        Player attacker = attacker(event.getEntity(), event.getSource().getEntity());
        if (attacker != null) {
            event.setCanceled(true);
            attacker.displayClientMessage(Component.translatable("message.wyverncraft.hub_peace"), true);
        }
    }

    @SubscribeEvent
    static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                && attacker(event.getEntity(), event.getEffectSource()) != null) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** The player who fights another one while one of them is at the hub, also through a pet, or null. */
    @Nullable
    private static Player attacker(Entity victim, @Nullable Entity source) {
        Entity by = source instanceof OwnableEntity pet && pet.getOwner() != null ? pet.getOwner() : source;
        return victim instanceof Player && by instanceof Player attacker && attacker != victim && (Hub.isInside(victim) || Hub.isInside(attacker))
                ? attacker : null;
    }
}
