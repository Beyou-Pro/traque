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

import java.util.List;
import java.util.Set;

/**
 * The focus attack, server side. The key only gives a small blow. When that one meets an open wound, the big attack follows, in one move or several: the creature
 * cannot move, the weapon hurts it whenever it touches it, the last blow bursts the wound, and stuns the creature.
 */
final class Focus {
    /** From the chest. More than the blade: many wounds are higher than a low sweep. */
    private static final double REACH = 4;
    /** Cosine of the angle on each side of the swing. */
    private static final double AHEAD = Math.cos(Math.toRadians(80));
    /** Farther than this from the creature, the last blow bursts nothing. */
    private static final double KEEPS_WITHIN = 12;
    /** A blade that passes this near the creature cuts it: its boxes are not exactly its body. */
    private static final double TOUCHES_WITHIN = 1;
    /** What the attack holds is free this soon after it. */
    private static final int LETS_GO = 3;

    private Focus() {}

    /**
     * @param met  the creatures that this tick would hurt. One whose wound is held is hurt there and nowhere else.
     * @param path of the blade during this tick
     * @return the wound to strike now, whatever the blade meets, or null
     */
    @Nullable
    static Swing.Seized follow(ServerPlayer player, CombatState state, Set<Entity> met, Vec3[] path) {
        Swing swing = player.getData(HunterData.SWING);
        return switch (state.attack().focus()) {
            case NONE -> null;
            case SEIZES -> swing.seized() == null ? find(player, swing) : null;
            case HOLDS, BURSTS -> {
                Swing.Seized wound = swing.seized();
                if (wound == null || !wound.creature().isAlive() || wound.creature().level() != player.level() || !Swings.canHurt(player, wound.box())
                        || Swings.nearest(wound.box().getBoundingBox(), player.position()).distanceTo(player.position()) > KEEPS_WITHIN) {
                    yield null;
                }
                met.remove(wound.creature());
                boolean last = state.attack().focus() == Attack.Focus.BURSTS && state.attack().isLastRound(state.ticks());
                boolean hits = last ? state.ticks() == state.attack().move().hitsTo() : isTouched(wound, path);
                yield hits ? wound : null;
            }
        };
    }

    private static boolean isTouched(Swing.Seized wound, Vec3[] path) {
        List<? extends Entity> body = wound.creature().isMultipartEntity() ? List.of(wound.creature().getParts()) : List.of(wound.creature());
        return body.stream().anyMatch(box -> Swings.meets(path, box.getBoundingBox().inflate(TOUCHES_WITHIN)) < path.length);
    }

    /** The wound aimed at, or else the nearest one. */
    @Nullable
    private static Swing.Seized find(ServerPlayer player, Swing swing) {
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
        return best;
    }

    /** The small blow hurt the wound. */
    static void seize(ServerPlayer player, Swing.Seized wound) {
        player.setData(HunterData.SWING, player.getData(HunterData.SWING).withSeized(wound));
        hold(wound);
        SwingEffects.seized(player, wound.box().getBoundingBox());
    }

    /** At each tick of the attack. Once the hunter does anything else, the creature is free and the wound is lost. */
    static void hold(ServerPlayer player, CombatState state) {
        Swing.Seized wound = player.getData(HunterData.SWING).seized();
        if (wound != null && state.attack() != null && state.attack().focus() != Attack.Focus.NONE && wound.creature().isAlive()) {
            hold(wound);
        }
    }

    private static void hold(Swing.Seized wound) {
        ((Woundable) wound.creature()).seizeWound(wound.part(), LETS_GO);
        if (!Ailments.isStunned(wound.creature())) {
            Ailments.pin(wound.creature(), LETS_GO);
        }
    }

    /** After the last blow, whether it killed the creature or not. The stun begins at once, and the time the hunter needs to get up does not count. */
    static void burst(ServerPlayer player, CombatState state, Swing.Seized wound, Vec3 where) {
        ((Woundable) wound.creature()).burstWound(wound.part());
        int stun = WoundConfig.focusStunTicks();
        if (stun > 0) {
            Ailments.stunFor(wound.creature(), stun + state.attack().move().ticks() - state.ticks());
        }
        SwingEffects.burst(player, where);
    }
}
