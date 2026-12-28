package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.baton.BeastWatch;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** How the attack of a creature finds those it hurts: the great beasts hurt all that lives, the sparring dummy only players. */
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
     * One tick of an attack. Server side. The players who do not take part in the hunt of a reserved beast are not hurt.
     *
     * @param shoulder height the blows come from: a lower wall does not stop them
     * @param type     what the game knows about the blows: their death message, and whether they are heavy
     * @param reached  by this attack until now, which gets the new ones
     * @return the ones who lost health: a guard or an armour may have stopped the rest
     */
    public static List<LivingEntity> strike(LivingEntity creature, BeastMove move, int ticks, double shoulder, Reached reached, Holder<DamageType> type) {
        return strike(creature, move, new BlowArea.Slice(creature, move, ticks, 0), creature.position().add(0, shoulder, 0), reached, type);
    }

    /** Lets the same attack hurt the same ones again. The game protects whoever has just been hurt: only from the others here. */
    static void again(LivingEntity creature, Reached reached) {
        reached.hurt().forEach(id -> {
            Entity one = creature.level().getEntity(id);
            if (one != null) {
                one.invulnerableTime = 0;
            }
        });
        reached.clear();
    }

    /**
     * The same for an attack that is not a zone around the creature: a ray, something that falls from the sky.
     *
     * @param area    where it hurts at this tick
     * @param from    where the blows come from: what is behind a wall seen from there is safe
     */
    static List<LivingEntity> strike(LivingEntity creature, BeastMove move, BlowArea area, Vec3 from, Reached reached, Holder<DamageType> type) {
        BeastWatch.blow(creature, area::shown);
        DamageSource blow = new Blow(type, creature, move.harm());
        Hunt hunt = Hunts.of(creature);
        List<LivingEntity> hurt = new ArrayList<>();
        for (LivingEntity one : around(creature, area)) {
            if (reached.hurt().contains(one.getId()) || !one.isAlive() || !isHunter(hunt, one) || !area.covers(one) || isWallBefore(creature, from, one)) {
                continue;
            }
            // A roll only avoids the blow while it is safe: this one can still hit a moment later.
            if (one instanceof Player player && CombatRules.isInvulnerable(Combat.get(player))) {
                if (player instanceof ServerPlayer hunter && reached.avoided().add(player.getId())) {
                    Rolls.avoided(hunter);
                }
                continue;
            }
            reached.hurt().add(one.getId());
            float health = one.getHealth() + one.getAbsorptionAmount();
            one.hurt(blow, move.damage());
            // The game does not say whether a guard stopped the blow: the health does.
            if (one.isAlive() && one.getHealth() + one.getAbsorptionAmount() < health) {
                hurt.add(one);
            }
        }
        return hurt;
    }

    private static List<LivingEntity> around(LivingEntity creature, BlowArea area) {
        List<LivingEntity> all = new ArrayList<>(creature.level().players());
        if (creature instanceof GreatBeast<?, ?>) {
            all.addAll(creature.level().getEntitiesOfClass(LivingEntity.class, area.bounds(), one -> one != creature && !(one instanceof Player)));
        }
        return all;
    }

    private static boolean isHunter(@Nullable Hunt hunt, LivingEntity one) {
        return hunt == null || !(one instanceof Player) || hunt.has(one.getUUID());
    }

    private static boolean isWallBefore(LivingEntity creature, Vec3 from, LivingEntity one) {
        AABB box = one.getBoundingBox();
        Vec3 chest = new Vec3(one.getX(), Mth.clamp(from.y, box.minY, box.maxY), one.getZ());
        return creature.level().clip(new ClipContext(from, chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, creature))
                .getType() != HitResult.Type.MISS;
    }
}
