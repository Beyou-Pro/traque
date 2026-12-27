package dev.wyverncraft.combat;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.combat.rules.Aiming;
import dev.wyverncraft.net.AimRequest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** The part of a creature that a player chose to strike. The client chooses and says it, both sides read it, only the server counts it. */
public final class Aims {
    /** @param boxes what covers the part now, the one to show first */
    public record Target(LivingEntity creature, WheelPart part, List<CreaturePart<?>> boxes) {
        /** The box that the player is the closest to: a tail is long. */
        CreaturePart<?> nearestTo(Player player) {
            return boxes.stream().min(Comparator.comparingDouble(box -> box.position().subtract(player.position()).horizontalDistanceSqr()))
                    .orElseThrow();
        }
    }

    private Aims() {}

    public static Aim get(Player player) {
        return player.getData(Wyverncraft.AIM);
    }

    public static void store(Player player, Aim aim) {
        player.setData(Wyverncraft.AIM, aim);
    }

    /** What the player aims at now, or null. */
    @Nullable
    public static Target of(Player player) {
        return find(player, get(player));
    }

    /** What this means for that player, or null when it is dead, gone, too far, or never was a part. */
    @Nullable
    static Target find(Player player, Aim aim) {
        if (aim.creatureId() < 0 || !(player.level().getEntity(aim.creatureId()) instanceof LivingEntity creature)
                || !(creature instanceof CreaturePart.Owner owner) || !creature.isAlive()
                || aim.part() < 0 || aim.part() >= owner.wheel().size()) {
            return null;
        }
        double farthest = Aiming.LOST_BEYOND + (player.level().isClientSide ? 0 : Aiming.LEEWAY);
        WheelPart part = owner.wheel().get(aim.part());
        List<CreaturePart<?>> boxes = owner.boxes(part);
        return boxes.isEmpty() || creature.distanceToSqr(player) > farthest * farthest ? null : new Target(creature, part, boxes);
    }

    /** From the player to the part, along the ground. */
    static Vec3 way(Player player, Target target) {
        return target.nearestTo(player).position().subtract(player.position()).multiply(1, 0, 1);
    }

    /** The way an attack goes if it starts now: to the part aimed at when it is near enough, or where the player looks. */
    public static float yaw(Player player, float look) {
        Target target = of(player);
        if (target == null) {
            return look;
        }
        Vec3 way = way(player, target);
        return Aiming.yaw(way.x, way.z, look);
    }

    /** Server side. */
    public static void answer(ServerPlayer player, AimRequest request) {
        store(player, find(player, request.aim()) == null ? Aim.NONE : request.aim());
    }
}
