package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.BeastThought.Pause;
import dev.wyverncraft.beast.rules.BloodClawMind;
import dev.wyverncraft.beast.rules.BloodClawMove;
import dev.wyverncraft.beast.rules.BloodClawMove.Blow;
import dev.wyverncraft.beast.rules.BloodClawMove.Tempo;
import dev.wyverncraft.beast.rules.BloodClawTemper;
import dev.wyverncraft.beast.rules.BloodClawTemper.Mood;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.harm.Bleeding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * A long and lean predator, red, on four legs. It never holds its ground: it turns around its prey, crosses the place, leaps from the walls,
 * and its claws make bleed. {@link BloodClawHunt} decides what it does.
 */
public final class BloodClaw extends GreatBeast<BloodClawMove, BeastThought> {
    /** It jumps to a wall from here, in blocks of an ordinary one. */
    static final double JUMPS_TO_WALL = 5;

    private static final float TIRED_TURN = 4, DIVE_TURN = 45;
    /** Ticks to go from one pose to another that does not begin like it ends. */
    private static final float EASE = 5;
    /** An attack that follows another begins this long after the blow. */
    private static final int CHAINS_AFTER = 4;
    /** Of its middle when it clings to a wall: above the ground, and away from the wall. */
    private static final double CLINGS_AT = 2.2, OFF_THE_WALL = 1.45;

    /** The {@link Tempo} of the current move: it keeps it to its end. */
    private static final EntityDataAccessor<Integer> TEMPO = SynchedEntityData.defineId(BloodClaw.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(BloodClaw.class, EntityDataSerializers.INT);
    private static final int FURY_BIT = 1, TIRED_BIT = 1 << 1;

    private static final String TEMPER_TAG = "Temper", MET_TAG = "Met";
    private static final DustParticleOptions TRAIL = new DustParticleOptions(new Vector3f(0.85f, 0.08f, 0.08f), 0.9f);

    /** A place where it can cling, and the way out of the wall. */
    record Wall(Vec3 at, Vec3 out) {}

    /** The pose that it leaves, and for how long. */
    private final float[] left = new float[BloodClawPoses.SIZE];
    private int easing = (int) EASE;

    // Server only
    private final BloodClawHunt hunt = new BloodClawHunt(this);
    private final BloodClawMind mind = new BloodClawMind();
    private final BloodClawTemper temper = new BloodClawTemper();
    /** What follows the current attack. */
    private final Deque<BloodClawMove> chain = new ArrayDeque<>();
    private final Reached reached = new Reached();
    private boolean roars, met;
    private Vec3 from = Vec3.ZERO, leap = Vec3.ZERO, aim = Vec3.ZERO;
    @Nullable
    private Wall wall;
    @Nullable
    private ItemEntity meal;

    public BloodClaw(EntityType<? extends BloodClaw> type, Level level) {
        super(type, level, BloodClawBody.SPECIES);
        xpReward = 50;
        huntWith(hunt);
        goalSelector.addGoal(3, new BloodClawScent(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attributes(550, 0.29);
    }

    @Override
    protected float turnPerTick() {
        return mood() == Mood.TIRED ? TIRED_TURN : super.turnPerTick();
    }

    // State

    private Tempo tempo() {
        int state = entityData.get(TEMPO);
        return new Tempo((state & FURY_BIT) != 0, (state & TIRED_BIT) != 0);
    }

    /** The tick of the current move, in the ordinary rhythm. 0 without one. */
    public float moment(float partialTick) {
        BloodClawMove move = move();
        return move == null ? 0 : move.moment(stateTicks() + partialTick, tempo());
    }

    public Mood mood() {
        return Mood.values()[Math.clamp(entityData.get(MOOD), 0, Mood.values().length - 1)];
    }

    /** It limps, and only wants to go home. */
    @Override
    public boolean isLimping() {
        return isAlive() && getHealth() < getMaxHealth() * BloodClawTemper.DYING_BELOW;
    }

    public int brokenForelegs() {
        return (isBroken(BloodClawBody.LEFT_FORELEG) ? 1 : 0) + (isBroken(BloodClawBody.RIGHT_FORELEG) ? 1 : 0);
    }

    BloodClawMind mind() {
        return mind;
    }

    boolean isFed() {
        return temper.isFed();
    }

    boolean wantsToRoar() {
        return roars || !met;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TEMPO, 0).define(MOOD, 0);
    }

    @Override
    protected void leaves(float[] held) {
        easing = 0;
        System.arraycopy(held, 0, left, 0, left.length);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray(TEMPER_TAG, temper.save());
        tag.putBoolean(MET_TAG, met);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        temper.load(tag.getIntArray(TEMPER_TAG));
        entityData.set(MOOD, temper.mood().ordinal());
        met = tag.getBoolean(MET_TAG);
        // Saved in the middle of a dive.
        setNoGravity(tag.getBoolean("NoAI") && isNoGravity());
    }

    @Override
    public void tick() {
        super.tick();
        easing++;
        if (level().isClientSide) {
            breath();
        }
    }

    /** Client side. Steam in its fury, drool when it can no more. */
    private void breath() {
        Mood mood = mood();
        if (!isAlive() || mood == Mood.ORDINARY || tickCount % (mood == Mood.FURY ? 2 : 5) != 0) {
            return;
        }
        Vec3 mouth = find(new BeastPart.Point("jaw", 0, 0, -15)), way = Vec3.directionFromRotation(0, getYRot()).scale(0.06);
        level().addParticle(mood == Mood.FURY ? ParticleTypes.WHITE_SMOKE : ParticleTypes.FALLING_WATER, mouth.x + (random.nextDouble() - 0.5) * 0.3, mouth.y,
                mouth.z + (random.nextDouble() - 0.5) * 0.3, way.x, 0.04, way.z);
    }

    // Moves. All that follows is on the server.

    /** Starts this attack, and decides what will follow it. */
    void beginAll(BloodClawMove first) {
        begin(first);
        chain.addAll(BloodClawMind.chain(first, mood() == Mood.FURY, mood() == Mood.TIRED, random.nextDouble()));
    }

    /** Starts this move at once, and drops what had to follow. */
    @Override
    public void begin(BloodClawMove next) {
        chain.clear();
        start(next);
    }

    private void start(BloodClawMove next) {
        Mood mood = mood();
        entityData.set(TEMPO, (mood == Mood.FURY ? FURY_BIT : 0) | (mood == Mood.TIRED ? TIRED_BIT : 0));
        leap = Vec3.ZERO;
        setNoGravity(false);
        if (next.isAttack()) {
            mind.began(next);
        }
        if (next != BloodClawMove.FEAST) {
            meal = null;
        }
        super.begin(next);
    }

    @Override
    protected void act(BloodClawMove move, int tick, @Nullable LivingEntity target) {
        // Each one is recognised without being seen.
        switch (move) {
            case SLASH -> playSound(SoundEvents.CAT_HISS, 1.5f, 0.55f);
            case BITE -> playSound(SoundEvents.WOLF_GROWL, 2, 0.6f);
            case FEINT -> playSound(SoundEvents.FOX_AGGRO, 1.5f, 0.55f);
            case POUNCE -> playSound(SoundEvents.RAVAGER_ROAR, 1.2f, 1.7f);
            case RICOCHET -> playSound(SoundEvents.PHANTOM_SWOOP, 2, 0.6f);
            case SWEEP -> playSound(SoundEvents.SKELETON_AMBIENT, 2, 0.5f);
            case SLAM -> playSound(SoundEvents.POLAR_BEAR_WARNING, 2, 0.6f);
            case FLURRY -> playSound(SoundEvents.WARDEN_ANGRY, 2, 1.3f);
            case STAGGER, TOPPLE -> playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 1.2f);
            case ROAR, FEAST -> {}
        }
    }

    /** Starts to run up this wall. */
    void cling(Wall to) {
        beginAll(BloodClawMove.RICOCHET);
        wall = to;
        from = position();
    }

    /** What had to follow is in {@link #chain}. */
    @Nullable
    @Override
    protected Pause<BeastThought> pauseAfter(BloodClawMove move, int before) {
        return null;
    }

    /** Its own hunt decides, see {@link BloodClawMind}. */
    @Override
    protected boolean suits(BloodClawMove move, double distance, double angle, boolean turnsFirst) {
        return move.isAttack() && move.suits(distance, angle);
    }

    @Override
    protected void recover() {
        super.recover();
        chain.clear();
        hunt.forget();
        temper.calm();
        entityData.set(MOOD, 0);
        roars = met = false;
    }

    /** Heard from about 130 blocks, quieter with the distance. */
    @Override
    protected void call() {
        playSound(SoundEvents.WOLF_HOWL, 8, 0.5f);
    }

    @Override
    protected void customServerAiStep() {
        setAggressive(getTarget() != null);
        feel();
        super.customServerAiStep();
    }

    /** Its rhythm changes with its mood, and one attack may strike several times. */
    @Override
    protected void perform(BloodClawMove move, @Nullable LivingEntity target) {
        float before = moment(-1);
        float now = moment(0);
        if (!chain.isEmpty() && now >= move.recoversFrom() + CHAINS_AFTER && onGround()) {
            BloodClawMove next = chain.poll();
            if (target != null && distanceOnGround(target.position()) <= next.furthest() + 3) {
                start(next);
                return;
            }
            chain.clear();
        }
        if (stateTicks() >= move.length(tempo())) {
            rest();
            setNoGravity(false);
            hunt.leave();
            return;
        }
        if (target != null && move.aims(now) && move != BloodClawMove.RICOCHET && move != BloodClawMove.FEAST) {
            face(target);
        }
        play(move, before, now, target);
        for (Blow blow : move.blows()) {
            strike(move, blow, before, now);
        }
    }

    private void feel() {
        switch (temper.tick(getHealth() / getMaxHealth())) {
            case RAGES -> roars = true;
            case TIRES -> playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 0.8f);
            case STARVES -> hunt.starve();
            case RECOVERS, NOTHING -> {}
        }
        entityData.set(MOOD, temper.mood().ordinal());
    }

    private static boolean passes(double tick, float before, float now) {
        return before < tick && now >= tick;
    }

    /** What the move does besides hurting. Collisions and gravity stay the game's own, except along a wall. */
    private void play(BloodClawMove move, float before, float now, @Nullable LivingEntity target) {
        double since = now - move.strikesFrom();
        boolean strikes = passes(move.strikesFrom(), before, now);
        switch (move) {
            case SLASH, FLURRY -> {
                for (Blow blow : move.blows()) {
                    if (blow.claws() && now >= blow.from() - 1 && now <= blow.from() + 1) {
                        carry(BloodClawMove.SLASH_STEP);
                    } else if (!blow.claws() && blow.zone().from() == 0 && now >= blow.from() && now <= blow.to()) {
                        rush(now);
                    }
                }
            }
            case BITE -> {
                if (since >= 0 && now < move.recoversFrom()) {
                    rush(now);
                } else if (now >= move.recoversFrom() && now < move.recoversFrom() + 5) {
                    // It slides, then stops.
                    carry(BloodClawMove.RUSH_STEP * Math.pow(0.65, now - move.recoversFrom() + 1));
                }
            }
            case FEINT -> {
                if (strikes) {
                    setDeltaMovement(0, BloodClawMove.BACK_UP, 0);
                    hasImpulse = true;
                    dust(getX(), getZ(), 15);
                }
                if (passes(move.strikesFrom() + BloodClawMove.BACK_TICKS, before, now)) {
                    thud(20, 1.3f);
                }
                if (since >= 0 && since < BloodClawMove.BACK_TICKS) {
                    carry(-BloodClawMove.BACK_STEP);
                } else if (since >= BloodClawMove.BACK_TICKS && now < move.recoversFrom()) {
                    carry(BloodClawMove.RETURN_STEP);
                }
            }
            case POUNCE -> pounce(since, strikes, target);
            case RICOCHET -> ricochet(move, before, now, target);
            case SLAM -> {
                if (passes(move.blows().getFirst().from(), before, now)) {
                    thud(70, 0.7f);
                }
            }
            case ROAR -> {
                if (strikes) {
                    roar();
                }
            }
            case FEAST -> feast(before, now);
            case TOPPLE -> {
                if (passes(BloodClawPoses.TOPPLES_AT, before, now)) {
                    thud(50, 0.8f);
                }
            }
            case SWEEP, STAGGER -> {}
        }
    }

    /** One tick straight ahead, at this many blocks a tick. */
    private void carry(double step) {
        Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(step * getScale());
        setDeltaMovement(way.x, getDeltaMovement().y, way.z);
    }

    private void rush(float now) {
        carry(BloodClawMove.RUSH_STEP);
        if ((int) now % 2 == 0) {
            dust(getX(), getZ(), 5);
        }
    }

    private void pounce(double since, boolean strikes, @Nullable LivingEntity target) {
        if (strikes) {
            double distance = target == null ? 8 : distanceOnGround(target.position());
            leap = Vec3.directionFromRotation(0, getYRot()).scale(BloodClawMove.leapStep(distance) * getScale());
            setDeltaMovement(leap.x, BloodClawMove.LEAP_UP, leap.z);
            hasImpulse = true;
            dust(getX(), getZ(), 20);
        } else if (leap != Vec3.ZERO) {
            if (onGround() && since > 3) {
                leap = Vec3.ZERO;
                setDeltaMovement(0, getDeltaMovement().y, 0);
                thud(50, 1);
            } else if (since < BloodClawMove.LEAP_TICKS) {
                setDeltaMovement(leap.x, getDeltaMovement().y, leap.z);
            }
        }
    }

    /** Up the wall, a moment there, then straight to where its target was as it left. */
    private void ricochet(BloodClawMove move, float before, float now, @Nullable LivingEntity target) {
        if (wall == null) {
            return;
        }
        if (now < move.strikesFrom()) {
            setNoGravity(true);
            turnTowards(-wall.out.x, -wall.out.z, DIVE_TURN);
            Vec3 wanted = from.lerp(wall.at, BloodClawPoses.smooth(now / BloodClawMove.CLIMB_TICKS));
            setDeltaMovement(wanted.subtract(position()));
            if (passes(BloodClawMove.CLIMB_TICKS, before, now)) {
                playSound(SoundEvents.GRINDSTONE_USE, 2, 0.7f);
                Vec3 claws = wall.at.subtract(wall.out.scale(OFF_THE_WALL * getScale() - 0.1)).add(0, 1, 0);
                burst(crumbs(BlockPos.containing(claws.subtract(wall.out.scale(0.4)))), claws, 40);
            }
            return;
        }
        if (passes(move.strikesFrom(), before, now)) {
            aim = target == null ? position().add(wall.out.scale(6)).with(Direction.Axis.Y, from.y) : target.position();
            leap = aim.subtract(position()).scale(1.0 / BloodClawMove.DIVE_TICKS);
            playSound(SoundEvents.RAVAGER_ATTACK, 2, 0.8f);
        }
        if (leap == Vec3.ZERO) {
            return;
        }
        turnTowards(leap.x, leap.z, DIVE_TURN);
        setDeltaMovement(leap);
        if (now >= move.recoversFrom() || onGround() && now > move.strikesFrom() + 3) {
            leap = Vec3.ZERO;
            setNoGravity(false);
            setDeltaMovement(Vec3.ZERO);
            thud(90, 0.6f);
        }
    }

    private void roar() {
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 3, 1.35f);
        met = true;
        roars = false;
        double within = BloodClawMove.ROARS_WITHIN;
        for (Player player : level().players()) {
            if (canAttack(player) && distanceOnGround(player.position()) <= within) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BloodClawMove.STUN_TICKS, 6, false, false));
            }
        }
        Vec3 mouth = find(new BeastPart.Point("jaw", 0, 0, -15));
        ((ServerLevel) level()).sendParticles(mood() == Mood.FURY ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF, mouth.x, mouth.y, mouth.z, 30, 0.3, 0.3, 0.3, 0.12);
    }

    private void strike(BloodClawMove move, Blow blow, float before, float now) {
        int tick = (int) now;
        if (passes(blow.from(), before, now)) {
            if (blow.fresh()) {
                // The game protects whoever has just been hurt: only from the others here.
                level().players().stream().filter(player -> reached.hurt().contains(player.getId())).forEach(player -> player.invulnerableTime = 0);
                reached.clear();
            }
            playSound(blow.claws() || blow.zone().from() != 0 ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.EVOKER_FANGS_ATTACK, 1.5f, 0.7f);
        }
        if (tick < blow.from() || tick > blow.to()) {
            return;
        }
        boolean fury = tempo().fury(), tail = blow.zone().from() == 180;
        double strength = (fury ? BloodClawMove.FURY_DAMAGE : 1) * (move == BloodClawMove.SLAM && brokenForelegs() > 0 ? BloodClawMove.DULL_SLAM : 1)
                * (!blow.claws() && !tail && move != BloodClawMove.SLAM && isBroken(BloodClawBody.HEAD) ? BloodClawMove.DULL_JAWS : 1);
        var rules = blow.rules(getScale(), tail && isBroken(BloodClawBody.TAIL) ? BloodClawMove.SHORT_TAIL : 1, strength);
        trail(blow, tick);
        // The game does not say whether a guard stopped the blow: the health does.
        List<? extends Player> players = level().players().stream().filter(player -> !reached.hurt().contains(player.getId())).toList();
        float[] health = new float[players.size()];
        for (int i = 0; i < health.length; i++) {
            health[i] = players.get(i).getHealth() + players.get(i).getAbsorptionAmount();
        }
        BeastBlows.strike(this, rules, tick, species().shoulder() * getScale(), reached,
                (blow.heavy() ? damageSources().source(BeastBlows.CRUSHING) : damageSources().mobAttack(this)).typeHolder());
        for (int i = 0; i < health.length; i++) {
            if (players.get(i) instanceof ServerPlayer player && player.isAlive() && player.getHealth() + player.getAbsorptionAmount() < health[i]) {
                if (blow.claws()) {
                    Bleeding.claw(player, mood() == Mood.FURY, brokenForelegs());
                }
                if (!blow.heavy()) {
                    player.knockback(blow.push(), getX() - player.getX(), getZ() - player.getZ());
                    player.hurtMarked = true;
                }
            }
        }
    }

    /** Thin red lines behind the claws, and dust where the tail passes. */
    private void trail(Blow blow, int tick) {
        var level = (ServerLevel) level();
        var zone = blow.zone();
        double part = (tick - blow.from()) / (double) (blow.to() - blow.from() + 1);
        for (int i = 0; i < 4; i++) {
            double along = part + i / 4.0 / (blow.to() - blow.from() + 1), angle = (getYRot() - Mth.lerp(along, zone.from(), zone.to())) * Mth.DEG_TO_RAD;
            if (zone.from() == 180) {
                Vec3 at = position().add(-Math.sin(angle) * 4.5 * getScale(), 0.2, Math.cos(angle) * 4.5 * getScale());
                level.sendParticles(crumbs(BlockPos.containing(at.subtract(0, 0.5, 0))), at.x, at.y, at.z, 3, 0.2, 0, 0.2, 0.05);
            } else if (blow.claws() && zone.halfWidth() < 90) {
                for (double claw = 0; claw < 3; claw++) {
                    double far = (2.9 + claw * 0.45) * getScale();
                    level.sendParticles(TRAIL, getX() - Math.sin(angle) * far, getY() + (2 - 1.6 * along) * getScale(), getZ() + Math.cos(angle) * far, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    private void thud(int count, float pitch) {
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, pitch);
        dust(getX(), getZ(), count);
    }

    private ParticleOptions crumbs(BlockPos ground) {
        BlockState state = level().getBlockState(ground);
        return new BlockParticleOption(ParticleTypes.BLOCK, state.isAir() ? Blocks.DIRT.defaultBlockState() : state);
    }

    private void burst(ParticleOptions what, Vec3 at, int count) {
        double wide = 0.6 * getScale();
        ((ServerLevel) level()).sendParticles(what, at.x, at.y, at.z, count, wide, 0.2, wide, 0.15);
    }

    /** The closest wall that it can leap from towards this target, or null. */
    @Nullable
    Wall findWall(LivingEntity target) {
        double scale = getScale(), within = BloodClawMove.WALL_WITHIN * scale;
        Vec3 eye = position().add(0, 1.2, 0);
        Wall closest = null;
        for (int i = 0; i < 16; i++) {
            var hit = level().clip(new ClipContext(eye, eye.add(Vec3.directionFromRotation(0, i * 22.5f).scale(within)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.MISS || hit.getDirection().getAxis() == Direction.Axis.Y || !isHighWall(hit.getBlockPos())) {
                continue;
            }
            Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            Vec3 at = new Vec3(hit.getLocation().x, getY() + CLINGS_AT * scale, hit.getLocation().z).add(out.scale(OFF_THE_WALL * scale));
            if ((closest == null || at.distanceToSqr(position()) < closest.at.distanceToSqr(position()))
                    && at.distanceTo(target.position()) <= BloodClawMind.FAR * scale && level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at))
                    && isFree(at.add(0, 1, 0), target.getEyePosition())) {
                closest = new Wall(at, out);
            }
        }
        return closest;
    }

    private boolean isFree(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private boolean isHighWall(BlockPos at) {
        for (int up = 0; up < BloodClawMove.WALL_HEIGHT; up++) {
            BlockPos block = new BlockPos(at.getX(), getBlockY() + up, at.getZ());
            if (!level().getBlockState(block).isCollisionShapeFullBlock(level(), block)) {
                return false;
            }
        }
        return true;
    }

    // Meat

    private static boolean isMeat(ItemStack stack) {
        return stack.is(ItemTags.MEAT);
    }

    @Nullable
    ItemEntity closestMeat(double within) {
        return level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(within, 6, within), item -> item.isAlive() && isMeat(item.getItem())).stream()
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    /** Its head is over it. */
    boolean isAtMeat(ItemEntity meat) {
        return distanceOnGround(meat.position()) < 3.2 && Math.abs(meat.getY() - getY()) < 3;
    }

    /** A piece that it had hidden there. Nobody else can take it. */
    ItemEntity leaveMeat(Vec3 at) {
        var meat = new ItemEntity(level(), at.x, at.y + 0.3, at.z, Items.BEEF.getDefaultInstance());
        meat.setNeverPickUp();
        meat.setDeltaMovement(Vec3.ZERO);
        level().addFreshEntity(meat);
        return meat;
    }

    void eat(ItemEntity meat) {
        ItemStack left = meat.getItem().copy();
        left.shrink(1);
        if (left.isEmpty()) {
            meat.discard();
        } else {
            meat.setItem(left);
        }
    }

    void feastOn(ItemEntity meat) {
        begin(BloodClawMove.FEAST);
        meal = meat;
    }

    private void feast(float before, float now) {
        if (meal != null && meal.isAlive() && now < BloodClawMove.FEAST.recoversFrom()) {
            face(meal);
            if (stateTicks() % 6 == 0) {
                playSound(SoundEvents.GENERIC_EAT, 1.5f, 0.6f);
                burst(new ItemParticleOption(ParticleTypes.ITEM, meal.getItem()), find(new BeastPart.Point("jaw", 0, 0, -14)), 4);
            }
        }
        if (passes(BloodClawMove.FEAST.recoversFrom(), before, now)) {
            if (meal != null) {
                eat(meal);
            }
            temper.feast();
            roars = true;
        }
    }

    // Damage

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, mood() == Mood.FURY && !level().isClientSide ? amount * BloodClawMove.FURY_WEAKNESS : amount);
    }

    /** It does not finish its meal under the blows. */
    @Override
    public void onDamageTaken(DamageContainer hit) {
        super.onDamageTaken(hit);
        if (hit.getNewDamage() > 0 && move() == BloodClawMove.FEAST && !isDeadOrDying()) {
            begin(BloodClawMove.STAGGER);
        }
    }

    @Override
    protected void onBroken(BeastPart part, Vec3 at) {
        burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), at, 70);
        playSound(SoundEvents.SHIELD_BREAK, 2, 0.6f);
        playSound(SoundEvents.BONE_BLOCK_BREAK, 2, 0.6f);
    }

    /** Its fangs and its claws break, not a crest nor a leg. */
    @Override
    protected Component news(BeastPart part) {
        return part == BloodClawBody.TAIL ? super.news(part) : Component.translatable("message.wyverncraft.bloodclaw_broken_" + part.kind());
    }

    /** Already on the ground, it stays there. */
    @Nullable
    @Override
    protected BloodClawMove whenBroken(BeastPart part) {
        return move() == BloodClawMove.TOPPLE ? null : part.kind().equals(BodyPart.LEG) ? BloodClawMove.TOPPLE : BloodClawMove.STAGGER;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead) {
            chain.clear();
            setNoGravity(false);
        }
    }

    @Override
    protected void dying(int tick) {
        if (tick == BloodClawPoses.FALLS_AT) {
            thud(60, 0.7f);
        }
    }

    // Body

    double distanceOnGround(Vec3 at) {
        return at.subtract(position()).horizontalDistance() / getScale();
    }

    @Override
    public int getMaxHeadYRot() {
        return 60;
    }

    /** Its moves follow its rhythm, it never stands quite still, and it goes softly from one pose to the next. */
    @Override
    public void pose(float partialTick, float headYaw, float headPitch, float[] out) {
        BloodClawMove move = move();
        float age = tickCount + partialTick;
        if (move != null && !isDeadOrDying()) {
            BloodClawPoses.POSES.move(move, moment(partialTick), out);
        } else {
            super.pose(partialTick, headYaw, headPitch, out);
            if (!isDeadOrDying()) {
                BloodClawPoses.stalk(age, isAggressive() ? 0.3f : 1, out);
            }
        }
        if (!isDeadOrDying() && mood() == Mood.TIRED && (move == null || !move.isAttack())) {
            BloodClawPoses.pant(age, 1, out);
        }
        float eased = BloodClawPoses.smooth((easing + partialTick) / EASE);
        if (eased < 1) {
            for (int i = 0; i < out.length; i++) {
                out[i] = Mth.lerp(eased, left[i], out[i]);
            }
        }
    }

    @Override
    public float turned(float partialTick) {
        BloodClawMove move = move();
        return move == null || isDeadOrDying() ? 0 : (float) move.turn(moment(partialTick));
    }

    // Voice

    @Override
    protected SoundEvent getAmbientSound() {
        return isAggressive() ? SoundEvents.WOLF_GROWL : SoundEvents.FOX_SNIFF;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.POLAR_BEAR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(SoundEvents.WOLF_STEP, 0.6f, 0.6f);
    }

    @Override
    public float getVoicePitch() {
        return 0.55f + random.nextFloat() * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return 1.5f;
    }
}
