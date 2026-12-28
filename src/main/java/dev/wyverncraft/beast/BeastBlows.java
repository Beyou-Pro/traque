package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.harm.HarmSource;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.rules.Hunt;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How the attack of a creature finds the players it hurts. */
public final class BeastBlows {
    /** The heavy ones, that throw hunters to the ground. */
    public static final ResourceKey<DamageType> CRUSHING = ResourceKey.create(Registries.DAMAGE_TYPE, Wyverncraft.id("crushing"));

    /** Carries what the attack is made of. */
    private static final class Blow extends DamageSource implements HarmSource {
        private final HarmProfile harm;

        Blow(Holder<DamageType> type, LivingEntity creature, HarmProfile harm) {
            super(type, creature);
            this.harm = harm;
        }

        @Override
        public HarmProfile harm() {
            return harm;
        }
    }

    private BeastBlows() {}

    /**
     * One tick of an attack. Server side. The ones who do not take part in the hunt of a reserved beast are not hurt.
     *
     * @param shoulder height the blows come from: a lower wall does not stop them
     * @param type     what the game knows about the blows: their death message, and whether they are heavy
     * @param reached  by this attack until now, which gets the new ones
     */
    public static void strike(LivingEntity creature, BeastMove move, int ticks, double shoulder, Reached reached, Holder<DamageType> type) {
        DamageSource blow = new Blow(type, creature, move.harm());
        double sin = Math.sin(creature.getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(creature.getYRot() * Mth.DEG_TO_RAD);
        Hunt hunt = Hunts.of(creature);
        for (Player player : creature.level().players()) {
            double x = player.getX() - creature.getX(), z = player.getZ() - creature.getZ(), bottom = player.getY() - creature.getY();
            if (!reached.hurt().contains(player.getId()) && player.isAlive() && isHunter(hunt, player)
                    && move.hurts(ticks, x * cos + z * sin, z * cos - x * sin, player.getBbWidth() / 2,
                    bottom, bottom + player.getBbHeight()) && !isWallBefore(creature, shoulder, player)) {
                // A roll only avoids the blow while it is safe: this one can still hit a moment later.
                if (!CombatRules.isInvulnerable(Combat.get(player))) {
                    reached.hurt().add(player.getId());
                    player.hurt(blow, move.damage());
                } else if (player instanceof ServerPlayer hunter && reached.avoided().add(player.getId())) {
                    Rolls.avoided(hunter);
                }
            }
        }
    }

    private static boolean isHunter(@Nullable Hunt hunt, Player player) {
        return hunt == null || hunt.has(player.getUUID());
    }

    private static boolean isWallBefore(LivingEntity creature, double height, Player player) {
        Vec3 shoulder = creature.position().add(0, height, 0);
        AABB box = player.getBoundingBox();
        Vec3 chest = new Vec3(player.getX(), Mth.clamp(shoulder.y, box.minY, box.maxY), player.getZ());
        return creature.level().clip(new ClipContext(shoulder, chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, creature))
                .getType() != HitResult.Type.MISS;
    }
}
