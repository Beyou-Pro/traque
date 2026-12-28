package dev.wyverncraft.beast;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/** Finds the great beast that a player looks at from far away. The same on both sides. */
public final class Sight {
    private Sight() {}

    /** The living beast in the middle of the view, or null. Grass and glass hide nothing. */
    @Nullable
    public static GreatBeast<?, ?> beast(Player player, double reach) {
        Vec3 eye = player.getEyePosition(), way = player.getLookAngle().scale(reach);
        Vec3 end = player.level().clip(new ClipContext(eye, eye.add(way), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, new AABB(eye, end).inflate(1), entity -> living(entity) != null);
        return hit == null ? null : living(hit.getEntity());
    }

    /** The living beast that this is, or is a part of, or null. */
    @Nullable
    public static GreatBeast<?, ?> living(@Nullable Entity entity) {
        return (entity instanceof PartEntity<?> part ? part.getParent() : entity) instanceof GreatBeast<?, ?> beast && beast.isAlive() ? beast : null;
    }
}
