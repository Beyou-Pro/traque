package dev.wyverncraft.combat;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.WoundConfig;
import dev.wyverncraft.beast.Woundable;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.combat.rules.Aiming;
import dev.wyverncraft.combat.rules.Attack;
import dev.wyverncraft.combat.rules.BladePath.Blade;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.ComboStep;
import dev.wyverncraft.combat.rules.Footing;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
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

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The attacks. The server decides who is hit, from the path of the blade and never from the client. */
public final class Swings {
    private static final double BLADE_THICKNESS = 0.35;
    private static final double CHEST_HEIGHT = 0.65;
    private static final double MOVING_SPEED = 0.03;
    /** Holds a sliding hunter to the ground, step after step. */
    private static final double SLIDE_FALL = -0.6;

    private Swings() {}

    /** Whether the body keeps facing the same way, kept in {@link HunterData#SWING}, wherever the player looks. */
    public static boolean isTurned(CombatState state) {
        return state.stance() == Stance.ATTACKING || state.stance() == Stance.DOWNED;
    }

    private static boolean isAttack(CombatAction action) {
        return switch (action) {
            case PRIMARY, RELEASE, SECONDARY, BOTH, SPECIAL, SLIDE, GUARD, LOWER, FOCUS -> true;
            case DRAW, SHEATHE, ROLL -> false;
        };
    }

    /** From how the player moves. In water and on a ladder nobody jumps. */
    static Footing footing(Player player) {
        return footing(player, (player.level().isClientSide ? player.getDeltaMovement() : player.getKnownMovement()).horizontalDistance() > MOVING_SPEED);
    }

    private static Footing footing(Player player, boolean moving) {
        return !player.onGround() && !player.isInWater() && !player.onClimbable() ? Footing.AIRBORNE : moving ? Footing.MOVING : Footing.STANDING;
    }

    /**
     * The state after the attack action, or the current one when it cannot start. Same answer on both sides.
     *
     * @param moving whether the player walks
     */
    public static CombatState start(Player player, CombatAction action, boolean moving) {
        CombatState state = Combat.get(player);
        boolean able = isAttack(action) && Combat.canFight(player)
                && (action == CombatAction.RELEASE || action == CombatAction.LOWER || !player.isPassenger() && !player.isSleeping())
                && (action != CombatAction.SLIDE || Slopes.canStart(player));
        return able ? CombatRules.tryStart(state, action, Skills.handling(player), state.moves(), footing(player, moving)) : state;
    }

    /**
     * What the player can do next, see {@link ComboStep}.
     *
     * @param moving whether the player walks
     */
    public static List<ComboStep> next(Player player, boolean moving) {
        List<ComboStep> steps = Combat.canFight(player) ? ComboStep.next(Combat.get(player), footing(player, moving)) : List.of();
        return steps.stream().filter(step -> step.button() != CombatAction.SLIDE || Slopes.canStart(player)).toList();
    }

    /** Begins a new swing in that direction. */
    public static void face(Player player, float yaw) {
        player.setData(HunterData.SWING, new Swing(Mth.wrapDegrees(yaw)));
    }

    /**
     * Begins a new swing: towards the part the player aims at, or where the player looks. A charge and a guard always follow the look,
     * and the end of a focus attack goes on where it began.
     *
     * @param next the state that begins
     */
    public static void aim(Player player, CombatState next, float look) {
        if (next.attack() != null && next.attack().focus().goesOn()) {
            player.setData(HunterData.SWING, player.getData(HunterData.SWING).next());
            return;
        }
        boolean aimed = next.attack() != null;
        player.setData(HunterData.SWING, new Swing(Mth.wrapDegrees(aimed ? Aims.yaw(player, look) : look), aimed ? Aims.get(player) : Aim.NONE));
    }

    /** The same swing, a little to the side: the server knows better where the target is. */
    public static void correct(Player player, float yaw) {
        player.setData(HunterData.SWING, player.getData(HunterData.SWING).withYaw(Mth.wrapDegrees(yaw)));
    }

    /** Carries an attacking player forward for one tick. Collisions and gravity stay the game's own. */
    public static void push(Player player) {
        CombatState state = Combat.get(player);
        Attack attack = state.attack();
        if (attack == null && !state.isSliding() || !Combat.canFight(player) || player.isPassenger() || player.isFallFlying()
                || player.getAbilities().flying) {
            return;
        }
        if (attack == null) {
            Vec3 down = Vec3.directionFromRotation(0, player.getYRot()).scale(state.held().slide());
            player.setDeltaMovement(down.x, player.onGround() ? SLIDE_FALL : player.getDeltaMovement().y, down.z);
            return;
        }
        if (state.ticks() == 0 && attack.flow().leap() > 0) {
            player.setDeltaMovement(player.getDeltaMovement().x, attack.flow().leap(), player.getDeltaMovement().z);
        }
        Swing swing = player.getData(HunterData.SWING);
        double step = advance(player, swing, attack.advance(state.ticks()), player.position());
        // One more push of zero at the end, or the player would slide on, and fly off a ledge.
        if (attack.advance(state.ticks()) > 0 || attack.advance(state.ticks() - 1) > 0) {
            float yaw = swing.yaw() * Mth.DEG_TO_RAD;
            double x = -Math.sin(yaw) * step, z = Math.cos(yaw) * step;
            boolean stopped = step > 0 && isBodyAhead(player, x, z);
            player.setDeltaMovement(stopped ? 0 : x, player.getDeltaMovement().y, stopped ? 0 : z);
        }
    }

    /** On both sides, once per tick: some attacks follow the look of the player, slowly. */
    public static void steer(Player player, CombatState state) {
        double most = state.attack() == null ? 0 : state.attack().flow().steer();
        if (most > 0) {
            correct(player, Mth.approachDegrees(player.getData(HunterData.SWING).yaw(), player.getYRot(), (float) most));
        }
    }

    /** What is left of this step of the attack, from there. It never goes past the part aimed at. */
    private static double advance(Player player, Swing swing, double step, Vec3 from) {
        Aims.Target target = step > 0 ? Aims.find(player, swing.aim()) : null;
        return target == null ? step : Aiming.step(step, target.nearestTo(player).position().subtract(from).horizontalDistance());
    }

    /** The game lets players walk through creatures, but an attack that ends behind its target makes no sense. */
    private static boolean isBodyAhead(Player player, double x, double z) {
        AABB now = player.getBoundingBox(), then = now.move(x, 0, z);
        return !player.level().getEntities(player, then, other -> isBody(other)
                && !other.getBoundingBox().intersects(now)).isEmpty();
    }

    private static boolean isBody(Entity entity) {
        return entity instanceof CreaturePart<?> part ? part.kind().equals(BodyPart.BODY) && part.isPickable()
                : entity instanceof LivingEntity && entity.isPickable();
    }

    /** Server side. Every request gets exactly one answer, the client counts on it. */
    public static void answer(ServerPlayer player, AttackRequest request) {
        CombatState state = Combat.get(player);
        CombatState next = Float.isFinite(request.yaw()) ? start(player, request.action(), request.moving()) : state;
        boolean accepted = next != state;
        if (accepted) {
            aim(player, next, request.yaw());
            Combat.enter(player, next);
            PacketDistributor.sendToPlayersTrackingEntity(player, Combat.message(player));
        }
        PacketDistributor.sendToPlayer(player, new AttackAnswer(accepted, next, player.getData(HunterData.SWING).yaw()));
    }

    /** Server side, once per tick of an active player. */
    static void tick(ServerPlayer player, CombatState before, CombatState now) {
        steer(player, now);
        Focus.hold(player, now);
        if (now.isCharging()) {
            int level = now.chargeLevel(), last = before.chargeLevel();
            if (level != last) {
                SwingEffects.charge(player, level, level < last);
            }
        } else if (now.isHitting()) {
            boolean round = now.attack().isRound(now.ticks());
            boolean cuts = now.attack().focus() == Attack.Focus.BURSTS && !now.attack().isLastRound(now.ticks());
            if (!cuts && (round || !before.isHitting() || !before.isSameMove(now))) {
                SwingEffects.swing(player, now);
            }
            if (round) {
                player.getData(HunterData.SWING).again();
            }
            strike(player, now);
        } else if (now.stance() == Stance.DOWNED && now.ticks() == CombatRules.DOWNED_LANDS) {
            SwingEffects.landed(player);
        }
    }

    /** Hurts what the blade meets between the previous tick and this one. */
    private static void strike(ServerPlayer player, CombatState state) {
        Swing swing = player.getData(HunterData.SWING);
        Vec3[] path = path(player.position(), swing.yaw(), state.attack(), state.ticks());
        AABB reach = new AABB(path[0], path[1]);
        for (int i = 2; i < path.length; i += 2) {
            reach = reach.minmax(new AABB(path[i], path[i + 1]));
        }
        Vec3 chest = chest(player, player.position());
        List<Entity> around = player.level().getEntities(player, reach.inflate(BLADE_THICKNESS / 2), e -> canHurt(player, e));
        ItemStack weapon = Equipment.weapon(player);
        WeaponStats stats = Weapons.stats(weapon);
        Blow blow = empowered(state, state.attack().blow(stats.type(), state.charge()));
        // The big focus attack cuts all along, and only its last round is a blow of all its weight.
        boolean cuts = state.attack().focus() == Attack.Focus.BURSTS && !state.attack().isLastRound(state.ticks());
        if (cuts) {
            blow = blow.scaled(WoundConfig.focusCut());
        }
        // The weapon may break or fall while it hits.
        WeaponFamily family = WeaponFamilies.of(weapon);
        // The whole swing cuts with the edge it began with.
        int worn = swing.weapon() == weapon ? swing.worn() : 0;
        Sharpness sharpness = Weapons.edge(player).level(Weapons.edgeLost(player) - worn);
        boolean impact = false;
        int cost = 0;
        Map<Entity, Entity> targets = new LinkedHashMap<>();
        for (Entity found : around) {
            Entity whole = whole(found);
            Entity target = found == whole ? found : firstPart(player, around, whole, blow.type(), path, chest);
            if (target != null && (found != whole || isReached(player, target, path, chest))) {
                targets.put(whole, target);
            }
        }
        preferAimed(player, state, swing, around, targets, path, chest);
        Swing.Seized wound = Focus.follow(player, state, targets.keySet(), path);
        boolean seizes = state.attack().focus() == Attack.Focus.SEIZES, seized = false;
        if (wound != null) {
            targets.put(wound.creature(), wound.box());
            // The blade may have met another part of it on the way.
            if (seizes) {
                swing.touched().remove(wound.creature().getId());
            }
        }
        for (var found : targets.entrySet()) {
            Entity whole = found.getKey(), target = found.getValue();
            if (swing.touched().contains(whole.getId())) {
                continue;
            }
            Vec3 contact = nearest(target.getBoundingBox(), chest);
            swing.touched().add(whole.getId());
            boolean onHeld = wound != null && whole == wound.creature() && !seizes, bursts = onHeld && !cuts && state.attack().focus() == Attack.Focus.BURSTS;
            boolean onWound = state.attack().focus() == Attack.Focus.NONE && whole instanceof Woundable creature && creature.isWoundedAt(target);
            float factor = onHeld ? WoundConfig.focusDamage() : onWound ? WoundConfig.damage() : 1;
            Strike strike = Strike.of(player, stats, sharpness, factor == 1 ? blow : blow.scaled(factor), target, contact);
            if (hurt(player, target, whole, swing.yaw(), state, strike)) {
                if (onHeld && !bursts) {
                    SwingEffects.cut(player, target.getBoundingBox(), contact);
                }
                if (!cuts) {
                    SwingEffects.impact(player, contact, family, state);
                }
                impact |= !cuts;
                if (seizes && wound != null && whole == wound.creature() && wound.creature().isAlive()) {
                    Focus.seize(player, wound);
                    seized = true;
                }
                cost = Math.max(cost, blow.usesBlade() ? Edge.cost(strike.zone) : 0);
            }
            if (bursts) {
                Focus.burst(player, state, wound, contact);
            }
        }
        stun(player, state, swing, around, path);
        if (state.ticks() == state.attack().move().hitsTo() && state.attack().heft().shock() > 0 && player.onGround()) {
            impact |= shock(player, state, swing, stats, sharpness, blow, path[path.length - 1]);
        }
        // Whoever dies from thorns no longer holds the weapon.
        if (cost > worn && Equipment.weapon(player) == weapon) {
            boolean first = swing.weapon() != weapon;
            boolean spared = first ? Armour.worn(player).happens(SkillParameter.EDGE_KEPT, Skills.now(player), player.getRandom().nextFloat())
                    : swing.spared();
            player.setData(HunterData.SWING, player.getData(HunterData.SWING).withWear(weapon, spared ? 0 : worn + wear(player, weapon, cost - worn), spared));
            if (first) {
                Skills.landed(player);
            }
        }
        if (impact) {
            boolean landed = !seizes || seized;
            if (landed) {
                Combat.store(player, Combat.get(player).withLanded());
            }
            PacketDistributor.sendToPlayer(player, new Impact(state.charge(), landed ? state.move() : ""));
        }
    }

    /** Those that this swing hurt, once it reaches their head: it may meet the rest of the body first. */
    private static void stun(ServerPlayer player, CombatState state, Swing swing, List<Entity> around, Vec3[] path) {
        if (state.attack().heft().stun() <= 0) {
            return;
        }
        for (Entity found : around) {
            if (whole(found) instanceof LivingEntity creature && swing.touched().contains(creature.getId()) && !swing.heads().contains(creature.getId())
                    && Ailments.head(creature).stream().anyMatch(head -> meets(path, head) < path.length)) {
                swing.heads().add(creature.getId());
                var power = state.power() ? state.moves().power() : null;
                Ailments.stun(creature, state.attack().heft().stun() * (power == null ? 1 : power.stun()));
            }
        }
    }

    /** The ground shakes where the blade stopped: half of the blow for those around that it did not touch. */
    private static boolean shock(ServerPlayer player, CombatState state, Swing swing, WeaponStats stats, Sharpness sharpness, Blow blow, Vec3 tip) {
        double reach = state.attack().heft().shock();
        Vec3 centre = new Vec3(tip.x, player.getY(), tip.z);
        SwingEffects.shock(player, centre, reach);
        Blow half = blow.scaled(0.5f);
        Map<Entity, Entity> shaken = new LinkedHashMap<>();
        for (Entity found : player.level().getEntities(player, new AABB(centre, centre).inflate(reach, 1, reach), e -> canHurt(player, e))) {
            Vec3 at = nearest(found.getBoundingBox(), centre);
            if (at.distanceTo(centre) <= reach && !swing.touched().contains(whole(found).getId()) && !isWallBetween(player, centre.add(0, 0.5, 0), at)) {
                shaken.putIfAbsent(whole(found), found);
            }
        }
        boolean hurt = false;
        for (var found : shaken.entrySet()) {
            swing.touched().add(found.getKey().getId());
            Vec3 at = nearest(found.getValue().getBoundingBox(), centre);
            hurt |= hurt(player, found.getValue(), found.getKey(), swing.yaw(), state, Strike.of(player, stats, sharpness, half, found.getValue(), at));
        }
        return hurt;
    }

    /** With what the hunter gathered in the weapon. */
    private static Blow empowered(CombatState state, Blow blow) {
        var power = state.power() ? state.moves().power() : null;
        return power == null || !blow.usesBlade() ? blow : blow.scaled(power.damage());
    }

    /**
     * On the creature the player aims at, the chosen part is the one hurt as soon as the blade meets it. Another part met on the way there
     * waits as long as the rest of the swing still goes to the chosen one, then takes the blow.
     *
     * @param targets what the blade would hurt now, by creature
     */
    private static void preferAimed(ServerPlayer player, CombatState state, Swing swing, List<Entity> around, Map<Entity, Entity> targets,
                                    Vec3[] path, Vec3 chest) {
        Aims.Target aimed = Aims.find(player, swing.aim());
        if (aimed == null || swing.touched().contains(aimed.creature().getId())) {
            return;
        }
        LivingEntity creature = aimed.creature();
        var chosen = aimed.boxes().stream().filter(box -> around.contains(box) && isReached(player, box, path, chest))
                .min(Comparator.comparingInt(box -> meets(path, box.getBoundingBox())));
        if (chosen.isPresent()) {
            targets.put(creature, chosen.get());
            return;
        }
        Entity met = targets.get(creature);
        if (met == null && swing.passed() != 0) {
            for (PartEntity<?> part : creature.getParts()) {
                met = part.getId() == swing.passed() && canHurt(player, part) ? part : met;
            }
        }
        if (met == null) {
            return;
        }
        if (willReach(player, state, swing, aimed)) {
            targets.remove(creature);
            player.setData(HunterData.SWING, swing.withPassed(met.getId()));
        } else {
            targets.put(creature, met);
        }
    }

    /** Whether the rest of the swing meets this part, if nothing moves but the player with the attack. */
    private static boolean willReach(ServerPlayer player, CombatState state, Swing swing, Aims.Target aimed) {
        Vec3 ahead = Vec3.directionFromRotation(0, swing.yaw()), feet = player.position();
        for (int ticks = state.ticks() + 1; state.at(ticks).isHitting(); ticks++) {
            CombatState then = state.at(ticks);
            feet = feet.add(ahead.scale(advance(player, swing, then.attack().advance(ticks), feet)));
            for (Vec3 from : List.of(player.position(), feet)) {
                Vec3[] path = path(from, swing.yaw(), then.attack(), ticks);
                Vec3 chest = chest(player, from);
                if (aimed.boxes().stream().anyMatch(box -> canHurt(player, box) && isReached(player, box, path, chest))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Where the arms are: a wall between this and the target stops the blow. */
    static Vec3 chest(Player player, Vec3 feet) {
        return feet.add(0, player.getBbHeight() * CHEST_HEIGHT, 0);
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
    private static Vec3[] path(Vec3 feet, float yaw, Attack attack, int ticks) {
        double from = ticks - 1;
        Blade first = attack.blade(from);
        Blade last = attack.blade(from + 1);
        double travel = new Vec3(first.tipX(), first.tipY(), first.tipZ())
                .distanceTo(new Vec3(last.tipX(), last.tipY(), last.tipZ()));
        int steps = 1 + Mth.ceil(travel / BLADE_THICKNESS);
        double sin = Math.sin(yaw * Mth.DEG_TO_RAD), cos = Math.cos(yaw * Mth.DEG_TO_RAD);
        Vec3[] path = new Vec3[2 * (steps + 1)];
        for (int i = 0; i <= steps; i++) {
            Blade blade = attack.blade(from + (double) i / steps);
            path[2 * i] = toWorld(feet, sin, cos, blade.hiltX(), blade.hiltY(), blade.hiltZ());
            path[2 * i + 1] = toWorld(feet, sin, cos, blade.tipX(), blade.tipY(), blade.tipZ());
        }
        return path;
    }

    private static Vec3 toWorld(Vec3 feet, double sin, double cos, double left, double up, double forward) {
        return feet.add(left * cos - forward * sin, up, left * sin + forward * cos);
    }

    /** The first place of the path where the blade meets this body, or its length if it never does. */
    static int meets(Vec3[] path, AABB body) {
        AABB thick = body.inflate(BLADE_THICKNESS / 2);
        for (int i = 0; i < path.length; i += 2) {
            if (thick.contains(path[i]) || thick.clip(path[i], path[i + 1]).isPresent()) {
                return i;
            }
        }
        return path.length;
    }

    static Vec3 nearest(AABB body, Vec3 point) {
        return new Vec3(Mth.clamp(point.x, body.minX, body.maxX), Mth.clamp(point.y, body.minY, body.maxY),
                Mth.clamp(point.z, body.minZ, body.maxZ));
    }

    static boolean isWallBetween(ServerPlayer player, Vec3 chest, Vec3 contact) {
        return player.level().clip(new ClipContext(chest, contact, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getType() != HitResult.Type.MISS;
    }

    /** Large creatures are made of several parts, but a swing hurts them once. */
    private static Entity whole(Entity target) {
        return target instanceof PartEntity<?> part ? part.getParent() : target;
    }

    static boolean canHurt(ServerPlayer player, Entity target) {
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

    /** What a big upward blow throws into the air. */
    private static boolean isLight(LivingEntity creature) {
        return !creature.isMultipartEntity() && creature.getBbWidth() <= 1.5 && creature.getBbHeight() <= 2.2;
    }

    private static boolean hurt(ServerPlayer player, Entity target, Entity whole, float yaw, CombatState state, Strike strike) {
        // Each target is reached once per swing, so what is left here comes from an earlier blow.
        target.invulnerableTime = 0;
        whole.invulnerableTime = 0;
        if (!target.hurt(strike, strike.damage.total())) {
            return false;
        }
        player.setLastHurtMob(whole);
        if (whole instanceof LivingEntity creature) {
            Ailments.exhaust(creature, state.attack().heft().exhaust());
        }
        // Thorns, and the enchantments of the weapon.
        EnchantmentHelper.doPostAttackEffects(player.serverLevel(), whole, strike);
        double knockback = state.attack().push(state.charge());
        if (knockback > 0 && whole instanceof LivingEntity living) {
            living.knockback(knockback,
                    Math.sin(yaw * Mth.DEG_TO_RAD), -Math.cos(yaw * Mth.DEG_TO_RAD));
        }
        double lift = state.attack().heft().lift();
        if (lift > 0 && whole instanceof LivingEntity living && !(whole instanceof Player) && isLight(living)) {
            living.setDeltaMovement(living.getDeltaMovement().add(0, lift * (1 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0));
            living.hurtMarked = true;
        }
        return true;
    }
}
