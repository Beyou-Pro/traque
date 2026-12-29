package dev.wyverncraft.combat;

import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.beast.WoundConfig;
import dev.wyverncraft.beast.Woundable;
import dev.wyverncraft.beast.Woundable.Wound;
import dev.wyverncraft.HunterData;
import dev.wyverncraft.combat.rules.Attack;
import dev.wyverncraft.combat.rules.CombatState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * The focus attack, server side. Its first blow takes hold of an open wound and of its creature, which stays there until the last one bursts the
 * wound. Without a wound both are ordinary blows.
 */
final class Focus {
    /** From the chest. More than the blade: many wounds are higher than a low sweep. */
    private static final double REACH = 4;
    /** Cosine of the angle on each side of the swing. */
    private static final double AHEAD = Math.cos(Math.toRadians(80));
    /** Farther than this from the creature, the last blow bursts nothing. */
    private static final double KEEPS_WITHIN = 12;
    /** The creature is held a little longer than the attack needs. */
    private static final int MARGIN = 10;

    private Focus() {}

    /**
     * @param met the creatures that this tick would hurt. One whose wound is held only takes the last blow, at the end of it.
     * @return the wound to strike now, whatever the blade meets, or null
     */
    @Nullable
    static Swing.Seized follow(ServerPlayer player, CombatState state, Set<Entity> met) {
        Swing swing = player.getData(HunterData.SWING);
        return switch (state.attack().focus()) {
            case NONE -> null;
            case SEIZES -> swing.seized() == null ? seize(player, state, swing) : null;
            case BURSTS -> {
                Swing.Seized wound = swing.seized();
                if (wound == null || !wound.creature().isAlive() || wound.creature().level() != player.level() || !Swings.canHurt(player, wound.box())
                        || Swings.nearest(wound.box().getBoundingBox(), player.position()).distanceTo(player.position()) > KEEPS_WITHIN) {
                    yield null;
                }
                met.remove(wound.creature());
                yield state.ticks() == state.attack().move().hitsTo() ? wound : null;
            }
        };
    }

    /** The wound aimed at, or else the nearest one. */
    @Nullable
    private static Swing.Seized seize(ServerPlayer player, CombatState state, Swing swing) {
        Vec3 chest = Swings.chest(player, player.position()), ahead = Vec3.directionFromRotation(0, swing.yaw());
        Aims.Target aimed = Aims.find(player, swing.aim());
        Swing.Seized best = null;
        double least = Double.MAX_VALUE;
        for (LivingEntity creature : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(chest, chest).inflate(4 * REACH), c -> c instanceof Woundable)) {
            for (Wound wound : ((Woundable) creature).wounds()) {
                Vec3 at = Swings.nearest(wound.box().getBoundingBox(), chest), way = at.subtract(chest).multiply(1, 0, 1);
                double distance = at.distanceTo(chest);
                if (distance > REACH || !Swings.canHurt(player, wound.box()) || way.length() > 0.5 && way.normalize().dot(ahead) < AHEAD
                        || Swings.isWallBetween(player, chest, at)) {
                    continue;
                }
                double worth = distance - (aimed != null && aimed.creature() == creature && aimed.part().name().equals(wound.part()) ? 2 * REACH : 0);
                if (worth < least) {
                    least = worth;
                    best = new Swing.Seized(creature, wound.box(), wound.part());
                }
            }
        }
        if (best != null) {
            Attack last = state.moves().attack(state.attack().flow().then());
            int held = state.attack().move().ticks() - state.ticks() + last.move().hitsTo() + MARGIN;
            ((Woundable) best.creature()).seizeWound(best.part(), held);
            Ailments.stunFor(best.creature(), held);
            player.setData(HunterData.SWING, swing.withSeized(best));
            SwingEffects.seized(player, best.box().getBoundingBox());
        }
        return best;
    }

    /** After the last blow, whether it killed the creature or not. */
    static void burst(ServerPlayer player, Swing.Seized wound, Vec3 where) {
        ((Woundable) wound.creature()).burstWound(wound.part());
        Ailments.stunFor(wound.creature(), WoundConfig.focusStunTicks());
        SwingEffects.burst(player, where);
    }
}
