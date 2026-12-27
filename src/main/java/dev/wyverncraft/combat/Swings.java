package dev.wyverncraft.combat;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.net.AttackAnswer;
import dev.wyverncraft.net.AttackRequest;
import dev.wyverncraft.net.Impact;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** The attacks. The server decides who is hit, from the path of the blade and never from the client. */
public final class Swings {
    private static final double BLADE_THICKNESS = 0.35;
    private static final double CHEST_HEIGHT = 0.65;
    /** Added to the push the game gives to any hurt entity. */
    private static final double KNOCKBACK_PER_CHARGE = 0.25, MOUNTAINFALL_KNOCKBACK = 0.5, KICK_KNOCKBACK = 0.4;

    private Swings() {}

    /** Whether the player is making an attack. */
    public static boolean isSwinging(CombatState state) {
        return Attacks.move(state) != null;
    }

    /** Whether the body keeps facing the same way, kept in {@link Wyverncraft#SWING}, wherever the player looks. */
    public static boolean isTurned(CombatState state) {
        return isSwinging(state) || state.stance() == Stance.DOWNED;
    }

    public static boolean isMountainfall(CombatState state) {
        return state.stance() == Stance.CLEAVING && state.combo() == Attacks.LAST_COMBO;
    }

    private static boolean isAttack(CombatAction action) {
        return switch (action) {
            case PRIMARY, RELEASE, SECONDARY, BOTH, GUARD, LOWER -> true;
            case DRAW, SHEATHE, ROLL -> false;
        };
    }

    /** The state after the attack action, or the current one when it cannot start. Same answer on both sides. */
    public static CombatState start(Player player, CombatAction action) {
        CombatState state = Combat.get(player);
        boolean able = isAttack(action) && Combat.canFight(player)
                && (action == CombatAction.RELEASE || action == CombatAction.LOWER || !player.isPassenger() && !player.isSleeping());
        return able ? CombatRules.tryStart(state, action, Skills.handling(player)) : state;
    }

    /** Begins a new swing in that direction. */
    public static void face(Player player, float yaw) {
        player.setData(Wyverncraft.SWING, new Swing(Mth.wrapDegrees(yaw)));
    }

    /** Carries an attacking player forward for one tick. Collisions and gravity stay the game's own. */
    public static void push(Player player) {
        CombatState state = Combat.get(player);
        if (!isSwinging(state) || !Combat.canFight(player) || player.isPassenger() || player.isFallFlying()
                || player.getAbilities().flying) {
            return;
        }
        double step = Attacks.advance(state);
        // One more push of zero at the end, or the player would slide on, and fly off a ledge.
        if (step > 0 || state.ticks() > 0 && Attacks.advance(state.at(state.ticks() - 1)) > 0) {
            float yaw = player.getData(Wyverncraft.SWING).yaw() * Mth.DEG_TO_RAD;
            double x = -Math.sin(yaw) * step, z = Math.cos(yaw) * step;
            boolean stopped = step > 0 && isBodyAhead(player, x, z);
            player.setDeltaMovement(stopped ? 0 : x, player.getDeltaMovement().y, stopped ? 0 : z);
        }
    }

    /** The game lets players walk through creatures, but an attack that ends behind its target makes no sense. */
    private static boolean isBodyAhead(Player player, double x, double z) {
        AABB now = player.getBoundingBox(), then = now.move(x, 0, z);
        return !player.level().getEntities(player, then, other -> isBody(other)
                && !other.getBoundingBox().intersects(now)).isEmpty();
    }

    private static boolean isBody(Entity entity) {
        return entity instanceof CreaturePart<?> part ? part.kind() == BodyPart.BODY && part.isPickable()
                : entity instanceof LivingEntity && entity.isPickable();
    }

    /** Server side. Every request gets exactly one answer, the client counts on it. */
    public static void answer(ServerPlayer player, AttackRequest request) {
        CombatState state = Combat.get(player);
        CombatState next = Float.isFinite(request.yaw()) ? start(player, request.action()) : state;
        boolean accepted = next != state;
        if (accepted) {
            face(player, request.yaw());
            Combat.enter(player, next);
            PacketDistributor.sendToPlayersTrackingEntity(player, Combat.message(player));
        }
        PacketDistributor.sendToPlayer(player, new AttackAnswer(accepted, next));
    }

    /** Server side, once per tick of an active player. */
    static void tick(ServerPlayer player, CombatState before, CombatState now) {
        if (Attacks.isCharging(now)) {
            int level = Attacks.chargeLevel(now), last = Attacks.chargeLevel(before);
            if (level != last) {
                SwingEffects.charge(player, level, level < last);
            }
        } else if (Attacks.isHitting(now)) {
            if (!Attacks.isHitting(before)) {
                SwingEffects.swing(player, now);
            }
            strike(player, now);
        } else if (now.stance() == Stance.DOWNED && now.ticks() == CombatRules.DOWNED_LANDS) {
            SwingEffects.landed(player);
        }
    }

    /** Hurts what the blade meets between the previous tick and this one. */
    private static void strike(ServerPlayer player, CombatState state) {
        Swing swing = player.getData(Wyverncraft.SWING);
        Vec3[] path = path(player.position(), swing.yaw(), state);
        AABB reach = new AABB(path[0], path[1]);
        for (int i = 2; i < path.length; i += 2) {
            reach = reach.minmax(new AABB(path[i], path[i + 1]));
        }
        ItemStack weapon = Equipment.weapon(player);
        WeaponStats stats = Weapons.stats(weapon);
        Blow blow = Attacks.blow(state, stats.type());
        // The whole swing cuts with the edge it began with.
        int worn = swing.weapon() == weapon ? swing.worn() : 0;
        Sharpness sharpness = Weapons.edge(player).level(Weapons.edgeLost(player) - worn);
        boolean impact = false;
        int cost = 0;
        Vec3 chest = player.position().add(0, player.getBbHeight() * CHEST_HEIGHT, 0);
        List<Entity> around = player.level().getEntities(player, reach.inflate(BLADE_THICKNESS / 2), e -> canHurt(player, e));
        for (Entity found : around) {
            Entity whole = whole(found);
            if (swing.touched().contains(whole.getId())) {
                continue;
            }
            Entity target = found == whole ? found : firstPart(player, around, whole, blow.type(), path, chest);
            if (target == null || found == whole && !isReached(player, target, path, chest)) {
                continue;
            }
            Vec3 contact = nearest(target.getBoundingBox(), chest);
            swing.touched().add(whole.getId());
            Strike strike = Strike.of(player, stats, sharpness, blow, target, contact);
            if (hurt(player, target, whole, swing.yaw(), state, strike)) {
                SwingEffects.impact(player, contact, state);
                impact = true;
                cost = Math.max(cost, blow.usesBlade() ? Edge.cost(strike.zone) : 0);
            }
        }
        // Whoever dies from thorns no longer holds the weapon.
        if (cost > worn && Equipment.weapon(player) == weapon) {
            boolean first = swing.weapon() != weapon;
            boolean spared = first ? Armour.worn(player).happens(SkillParameter.EDGE_KEPT, Skills.now(player), player.getRandom().nextFloat())
                    : swing.spared();
            player.setData(Wyverncraft.SWING, swing.withWear(weapon, spared ? 0 : worn + wear(player, weapon, cost - worn), spared));
            if (first) {
                Skills.landed(player);
            }
        }
        if (impact) {
            PacketDistributor.sendToPlayer(player, new Impact(state.charge()));
        }
    }

    /** Takes points from the edge, and tells how many it still had to give. */
    private static int wear(ServerPlayer player, ItemStack weapon, int points) {
        Edge edge = Weapons.edge(player);
        int before = Weapons.edgeLost(player), after = Math.min(before + points, edge.max());
        if (after != before) {
            weapon.set(Weapons.EDGE_LOST, after);
            Equipment.of(player).setChanged();
            if (edge.level(after) != edge.level(before)) {
                SwingEffects.dulled(player);
            }
        }
        return after - before;
    }

    private static boolean isReached(ServerPlayer player, Entity target, Vec3[] path, Vec3 chest) {
        return meets(path, target.getBoundingBox()) < path.length
                && !isWallBetween(player, chest, nearest(target.getBoundingBox(), chest));
    }

    /** The part of this creature that the blade meets first, the weakest one for this blow at the same moment, or null. */
    private static Entity firstPart(ServerPlayer player, List<Entity> around, Entity whole, PhysicalType type, Vec3[] path, Vec3 chest) {
        Entity first = null;
        int soonest = path.length;
        for (Entity part : around) {
            if (whole(part) != whole) {
                continue;
            }
            int met = meets(path, part.getBoundingBox());
            if ((met < soonest || met == soonest && first != null && Strike.zones(part).of(type) > Strike.zones(first).of(type))
                    && isReached(player, part, path, chest)) {
                first = part;
                soonest = met;
            }
        }
        return first;
    }

    /** Hilt and tip of the blade, in pairs, close enough together that nothing fits in between. */
    private static Vec3[] path(Vec3 feet, float yaw, CombatState state) {
        double from = state.ticks() - 1;
        Attacks.Blade first = Attacks.blade(state, from);
        Attacks.Blade last = Attacks.blade(state, from + 1);
        double travel = new Vec3(first.tipX(), first.tipY(), first.tipZ())
                .distanceTo(new Vec3(last.tipX(), last.tipY(), last.tipZ()));
        int steps = 1 + Mth.ceil(travel / BLADE_THICKNESS);
        double sin = Math.sin(yaw * Mth.DEG_TO_RAD), cos = Math.cos(yaw * Mth.DEG_TO_RAD);
        Vec3[] path = new Vec3[2 * (steps + 1)];
        for (int i = 0; i <= steps; i++) {
            Attacks.Blade blade = Attacks.blade(state, from + (double) i / steps);
            path[2 * i] = toWorld(feet, sin, cos, blade.hiltX(), blade.hiltY(), blade.hiltZ());
            path[2 * i + 1] = toWorld(feet, sin, cos, blade.tipX(), blade.tipY(), blade.tipZ());
        }
        return path;
    }

    private static Vec3 toWorld(Vec3 feet, double sin, double cos, double left, double up, double forward) {
        return feet.add(left * cos - forward * sin, up, left * sin + forward * cos);
    }

    /** The first place of the path where the blade meets this body, or its length if it never does. */
    private static int meets(Vec3[] path, AABB body) {
        AABB thick = body.inflate(BLADE_THICKNESS / 2);
        for (int i = 0; i < path.length; i += 2) {
            if (thick.contains(path[i]) || thick.clip(path[i], path[i + 1]).isPresent()) {
                return i;
            }
        }
        return path.length;
    }

    private static Vec3 nearest(AABB body, Vec3 point) {
        return new Vec3(Mth.clamp(point.x, body.minX, body.maxX), Mth.clamp(point.y, body.minY, body.maxY),
                Mth.clamp(point.z, body.minZ, body.maxZ));
    }

    private static boolean isWallBetween(ServerPlayer player, Vec3 chest, Vec3 contact) {
        return player.level().clip(new ClipContext(chest, contact, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getType() != HitResult.Type.MISS;
    }

    /** Large creatures are made of several parts, but a swing hurts them once. */
    private static Entity whole(Entity target) {
        return target instanceof PartEntity<?> part ? part.getParent() : target;
    }

    private static boolean canHurt(ServerPlayer player, Entity target) {
        Entity whole = whole(target);
        // A creature made of parts is hit on one of them, never on the box around it.
        if (target.isMultipartEntity() || !(whole instanceof LivingEntity) || !whole.isAlive() || !whole.isAttackable() || whole.isSpectator()
                || whole instanceof ArmorStand stand && stand.isMarker()) {
            return false;
        }
        if (whole instanceof Player other) {
            return player.canHarmPlayer(other);
        }
        boolean own = whole instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
        return !own && !player.isAlliedTo(whole);
    }

    private static boolean hurt(ServerPlayer player, Entity target, Entity whole, float yaw, CombatState state, Strike strike) {
        // Each target is reached once per swing, so what is left here comes from an earlier blow.
        target.invulnerableTime = 0;
        whole.invulnerableTime = 0;
        if (!target.hurt(strike, strike.damage.total())) {
            return false;
        }
        player.setLastHurtMob(whole);
        // Thorns, and the enchantments of the weapon.
        EnchantmentHelper.doPostAttackEffects(player.serverLevel(), whole, strike);
        double knockback = knockback(state);
        if (knockback > 0 && whole instanceof LivingEntity living) {
            living.knockback(knockback,
                    Math.sin(yaw * Mth.DEG_TO_RAD), -Math.cos(yaw * Mth.DEG_TO_RAD));
        }
        return true;
    }

    private static double knockback(CombatState state) {
        return state.stance() == Stance.KICKING ? KICK_KNOCKBACK
                : KNOCKBACK_PER_CHARGE * state.charge() + (isMountainfall(state) ? MOUNTAINFALL_KNOCKBACK : 0);
    }
}
