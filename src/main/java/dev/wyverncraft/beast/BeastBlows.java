package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** How the attack of a creature finds the players it hurts. */
public final class BeastBlows {
    private BeastBlows() {}

    /**
     * One tick of an attack. Server side.
     *
     * @param shoulder height the blows come from: a lower wall does not stop them
     * @param touched  ids of the players already hurt by this attack, which gets the new ones
     */
    public static void strike(LivingEntity creature, BeastMove move, int ticks, double shoulder, IntSet touched, DamageSource source) {
        double sin = Math.sin(creature.getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(creature.getYRot() * Mth.DEG_TO_RAD);
        for (Player player : creature.level().players()) {
            double x = player.getX() - creature.getX(), z = player.getZ() - creature.getZ(), bottom = player.getY() - creature.getY();
            // A roll only avoids the blow while it is safe: this one can still hit a moment later.
            if (!touched.contains(player.getId()) && player.isAlive() && !CombatRules.isInvulnerable(Combat.get(player))
                    && move.hurts(ticks, x * cos + z * sin, z * cos - x * sin, player.getBbWidth() / 2,
                    bottom, bottom + player.getBbHeight()) && !isWallBefore(creature, shoulder, player)) {
                touched.add(player.getId());
                player.hurt(source, move.damage());
            }
        }
    }

    private static boolean isWallBefore(LivingEntity creature, double height, Player player) {
        Vec3 shoulder = creature.position().add(0, height, 0);
        AABB box = player.getBoundingBox();
        Vec3 chest = new Vec3(player.getX(), Mth.clamp(shoulder.y, box.minY, box.maxY), player.getZ());
        return creature.level().clip(new ClipContext(shoulder, chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, creature))
                .getType() != HitResult.Type.MISS;
    }
}
