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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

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
     * @return the ones who lost health: a guard or an armour may have stopped the rest
     */
    public static List<ServerPlayer> strike(LivingEntity creature, BeastMove move, int ticks, double shoulder, Reached reached, Holder<DamageType> type) {
        return strike(creature, move, zone(creature, move, ticks, 0), creature.position().add(0, shoulder, 0), reached, type);
    }

    /**
     * Those that the zone of this attack covers at this tick.
     *
     * @param below how far it also goes under the feet of the creature, for one that flies
     */
    public static Predicate<Player> zone(LivingEntity creature, BeastMove move, int ticks, double below) {
        double sin = Math.sin(creature.getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(creature.getYRot() * Mth.DEG_TO_RAD);
        return player -> {
            double x = player.getX() - creature.getX(), z = player.getZ() - creature.getZ(), bottom = player.getY() - creature.getY();
            return move.hurts(ticks, x * cos + z * sin, z * cos - x * sin, player.getBbWidth() / 2, bottom, bottom + player.getBbHeight() + below);
        };
    }

    /** Those that a straight ray touches, this many blocks around it. */
    public static Predicate<Player> ray(Vec3 from, Vec3 to, double radius) {
        return player -> {
            AABB box = player.getBoundingBox().inflate(radius);
            return box.contains(from) || box.clip(from, to).isPresent();
        };
    }

    /** Lets the same attack hurt the same players again. The game protects whoever has just been hurt: only from the others here. */
    static void again(LivingEntity creature, Reached reached) {
        creature.level().players().stream().filter(player -> reached.hurt().contains(player.getId())).forEach(player -> player.invulnerableTime = 0);
        reached.clear();
    }

    /**
     * The same for an attack that is not a zone around the creature: a ray, something that falls from the sky.
     *
     * @param touches who is there at this tick
     * @param from    where the blows come from: what is behind a wall seen from there is safe
     */
    public static List<ServerPlayer> strike(LivingEntity creature, BeastMove move, Predicate<Player> touches, Vec3 from, Reached reached,
                                            Holder<DamageType> type) {
        DamageSource blow = new Blow(type, creature, move.harm());
        Hunt hunt = Hunts.of(creature);
        List<ServerPlayer> hurt = new ArrayList<>();
        for (Player player : creature.level().players()) {
            if (!reached.hurt().contains(player.getId()) && player.isAlive() && isHunter(hunt, player) && touches.test(player)
                    && !isWallBefore(creature, from, player)) {
                // A roll only avoids the blow while it is safe: this one can still hit a moment later.
                if (!CombatRules.isInvulnerable(Combat.get(player))) {
                    reached.hurt().add(player.getId());
                    float health = player.getHealth() + player.getAbsorptionAmount();
                    player.hurt(blow, move.damage());
                    // The game does not say whether a guard stopped the blow: the health does.
                    if (player instanceof ServerPlayer hunter && player.isAlive() && player.getHealth() + player.getAbsorptionAmount() < health) {
                        hurt.add(hunter);
                    }
                } else if (player instanceof ServerPlayer hunter && reached.avoided().add(player.getId())) {
                    Rolls.avoided(hunter);
                }
            }
        }
        return hurt;
    }

    private static boolean isHunter(@Nullable Hunt hunt, Player player) {
        return hunt == null || hunt.has(player.getUUID());
    }

    private static boolean isWallBefore(LivingEntity creature, Vec3 from, Player player) {
        AABB box = player.getBoundingBox();
        Vec3 chest = new Vec3(player.getX(), Mth.clamp(from.y, box.minY, box.maxY), player.getZ());
        return creature.level().clip(new ClipContext(from, chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, creature))
                .getType() != HitResult.Type.MISS;
    }
}
