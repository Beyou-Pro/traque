package dev.wyverncraft.beast;

import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.carving.Carcass;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.Carvings;
import dev.wyverncraft.beast.carving.Rewards;
import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.beast.rules.CorvalithBreaks;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithSize;
import dev.wyverncraft.beast.rules.CorvalithThought;
import dev.wyverncraft.beast.rules.Territory;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.hub.Hub;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.Quarry;
import dev.wyverncraft.hunt.rules.Engagement;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A tall raven on two legs, with a crest and a tail of crystal. Fast, and always ready to run rather than to die. Its tail
 * carries its leaps and its crystals: once cut, only the legs are left. {@link CorvalithHunt} decides what it does.
 *
 * <p>Every one has its own size, in the scale attribute of the game: 1 is {@link CorvalithSize#ORDINARY} blocks high. All the
 * distances written here and in the rules are those of that one.
 */
public final class Corvalith extends Monster implements CreaturePart.Owner, Carcass, Quarry {
    /** How long a body stays once it has fallen, in ticks, then how long it takes to fade away. */
    public static final int CORPSE_TICKS = 60 * 20, FADE_TICKS = 40;
    /** Of each player, on the body. */
    public static final int CARVINGS = 3;

    /** Degrees in one tick: half a turn takes more than two seconds. Only fear makes it faster. */
    private static final float TURN = 3.5f, FLEEING_TURN = 8;
    private static final int REST_LIMPING = 20;
    private static final double SHOULDER_HEIGHT = 2.6;
    /** Hunters further than this when a part breaks get nothing from it. */
    private static final double SHARES_WITHIN = 64;
    private static final int CORPSE_SYNC_TICKS = 20;
    /** How often it tells where it is. */
    private static final int DWELLS_TICKS = 40;

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.INT);
    /** The thought and its length, see {@link #think}. */
    private static final EntityDataAccessor<Integer> THOUGHT = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BROKEN = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CORPSE = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.INT);
    private static final int THOUGHT_LENGTH_SHIFT = 8;

    private static final String HEIGHT_TAG = "Height", PARTS_TAG = "PartDamage", FLED_TAG = "Fled", CORPSE_TAG = "CorpseTicks", HUNTERS_TAG = "Hunters",
            NATURAL_TAG = "Natural", SEEN_TAG = "Seen", HOME_TAG = "Home", RESERVED_TAG = "Reserved", RESTS_TAG = "RestsUntil", CONTRACT_TAG = "ForContract", TAIL_TAG = "SeveredTail", OLD_TAIL_BROKEN_TAG = "TailBroken", OLD_TAIL_DAMAGE_TAG = "TailDamage";
    private static final CorvalithMove[] MOVES = CorvalithMove.values();
    private static final CorvalithThought[] THOUGHTS = CorvalithThought.values();
    /** Its left leg is on the left of the wheel, as from behind it. */
    private static final List<WheelPart> WHEEL = List.of(
            onWheel(BeastPart.BODY, WheelPart.CENTRE, WheelPart.Fate.NONE), onWheel(BeastPart.HEAD, 0, WheelPart.Fate.BREAKS),
            onWheel(BeastPart.RIGHT_LEG, 90, WheelPart.Fate.BREAKS), onWheel(BeastPart.TAIL, 180, WheelPart.Fate.SEVERED),
            onWheel(BeastPart.LEFT_LEG, 270, WheelPart.Fate.BREAKS));
    private static final ResourceKey<LootTable> LOOT = Rewards.table("corvalith_body");

    /** One for each of {@link CorvalithSkeleton#BOXES}, in the same order. */
    private final CreaturePart<?>[] parts = CorvalithSkeleton.BOXES.stream()
            .map(box -> new CreaturePart<>(this, box.part(), box.width(), box.height())).toArray(CreaturePart<?>[]::new);
    private final CorvalithSkeleton skeleton = new CorvalithSkeleton();
    private final float[] pose = new float[CorvalithPoses.SIZE];
    private float partsScale = 1;
    /** The part being hurt right now, and the health it had just before. */
    private BeastPart struck = BeastPart.BODY;
    private float healthBefore;

    /** Since the move or the thought began, or since the last one ended. */
    private int stateTicks;
    /** Since its death. */
    private int corpseTicks;
    private final Carvings carvings = new Carvings(CARVINGS);

    // Client only: how much it steps on the spot, for its turns
    private float stepping, steppingBefore, steps;

    // Server only
    private final CorvalithHunt hunt = new CorvalithHunt(this);
    private final CorvalithBreaks breaks = new CorvalithBreaks();
    @Nullable
    private CorvalithMove last;
    private int thoughtBefore = CorvalithThought.CHAIN_TICKS, restTicks;
    private boolean fled;
    private Vec3 leap = Vec3.ZERO;
    private final Reached reached = new Reached();
    /** Every player who hurt it. */
    private final Set<UUID> hunters = new HashSet<>();
    @Nullable
    private UUID severedTail;
    /** It appeared by itself. Then the last time when somebody was close to it. */
    private boolean natural;
    /** It only exists for a contract. */
    private boolean forContract;
    private long seen;
    private final Engagement engagement = new Engagement();
    /** The middle of its territory: where it was on its first tick. */
    @Nullable
    private BlockPos home;
    /** Whether it knows that somebody hunts it, and until when nobody can after that. */
    private boolean reserved;
    private long restsUntil;
    /** On its way home for this many ticks, or 0. */
    private int returnTicks;

    public Corvalith(EntityType<? extends Corvalith> type, Level level) {
        super(type, level);
        xpReward = 40;
        moveControl = new CorvalithSteering(this);
        lookControl = new LookControl(this) {
            /** The game only does it on the way. Here the body does not follow the head. */
            @Override
            protected void clampHeadRotationToBody() {
                yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, getMaxHeadYRot());
            }
        };
        // Both sides must give the parts the same ids, so they follow the one of the beast.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        goalSelector.addGoal(1, hunt);
        goalSelector.addGoal(2, new CorvalithReturn(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }

    /** Called before the fields of this class exist: the hunt comes in the constructor. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // Size

    /** From the ground to the top of its crest at rest, in blocks. */
    public float getHeight() {
        return CorvalithSize.ORDINARY * getScale();
    }

    /** Server side. The attribute is saved and sent by the game, and carries the drawing, the shadow and the box around the body. */
    public void setHeight(float height) {
        getAttribute(Attributes.SCALE).setBaseValue(CorvalithSize.scale(height));
        refreshDimensions();
        placeParts();
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group) {
        setHeight(CorvalithSize.random(random::nextDouble));
        natural = reason == MobSpawnType.NATURAL;
        seen = level.getLevel().getGameTime();
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    // State

    /** The current move, or null between two of them. */
    @Nullable
    public CorvalithMove move() {
        int move = entityData.get(MOVE);
        return move > 0 && move <= MOVES.length ? MOVES[move - 1] : null;
    }

    /** What it does between two moves, or null when it hunts, wanders or attacks. */
    @Nullable
    public CorvalithThought thought() {
        int thought = entityData.get(THOUGHT) & (1 << THOUGHT_LENGTH_SHIFT) - 1;
        return thought > 0 && thought <= THOUGHTS.length ? THOUGHTS[thought - 1] : null;
    }

    private int thoughtLength() {
        return entityData.get(THOUGHT) >> THOUGHT_LENGTH_SHIFT;
    }

    /** Ticks since the current move began, 0 without one. */
    public float moveTicks(float partialTick) {
        return move() == null ? 0 : stateTicks + partialTick;
    }

    int stateTicks() {
        return stateTicks;
    }

    public boolean isBroken(BeastPart part) {
        return CorvalithBreaks.isBroken(entityData.get(BROKEN), part);
    }

    public boolean isTailBroken() {
        return isBroken(BeastPart.TAIL);
    }

    /** Slower, and it stops more often. */
    public boolean isLimping() {
        return isTailBroken() || isBroken(BeastPart.LEFT_LEG) || isBroken(BeastPart.RIGHT_LEG);
    }

    public boolean isFleeing() {
        return hunt.isFleeing();
    }

    boolean hasFled() {
        return fled;
    }

    void setFled() {
        fled = true;
    }

    @Nullable
    CorvalithMove lastMove() {
        return last;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0).define(THOUGHT, 0).define(BROKEN, 0).define(CORPSE, 0);
    }

    /** Clients count the ticks from the moment they learn about the move. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide) {
            if (MOVE.equals(key) || THOUGHT.equals(key)) {
                stateTicks = 0;
            } else if (CORPSE.equals(key)) {
                corpseTicks = entityData.get(CORPSE);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat(HEIGHT_TAG, getHeight());
        var damage = new CompoundTag();
        for (BeastPart part : BeastPart.values()) {
            if (breaks.damage(part) > 0) {
                damage.putFloat(Names.of(part), breaks.damage(part));
            }
        }
        tag.put(PARTS_TAG, damage);
        tag.putBoolean(FLED_TAG, fled);
        var players = new ListTag();
        hunters.forEach(player -> players.add(NbtUtils.createUUID(player)));
        tag.put(HUNTERS_TAG, players);
        tag.putInt(CORPSE_TAG, corpseTicks);
        carvings.save(tag);
        if (natural) {
            tag.putBoolean(NATURAL_TAG, true);
            tag.putLong(SEEN_TAG, seen);
        }
        if (home != null) {
            tag.put(HOME_TAG, NbtUtils.writeBlockPos(home));
        }
        tag.putBoolean(RESERVED_TAG, reserved);
        tag.putLong(RESTS_TAG, restsUntil);
        tag.putBoolean(CONTRACT_TAG, forContract);
        if (severedTail != null) {
            tag.putUUID(TAIL_TAG, severedTail);
        }
    }

    /** One without a height, from an older version or from a command, gets a random one. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setHeight(tag.contains(HEIGHT_TAG, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(HEIGHT_TAG) : CorvalithSize.random(random::nextDouble));
        CompoundTag damage = tag.getCompound(PARTS_TAG);
        for (BeastPart part : BeastPart.values()) {
            breaks.set(part, damage.getFloat(Names.of(part)));
        }
        // Before 0.12.0 only the tail could break.
        if (tag.contains(OLD_TAIL_DAMAGE_TAG)) {
            breaks.set(BeastPart.TAIL, tag.getBoolean(OLD_TAIL_BROKEN_TAG) ? CorvalithBreaks.strength(BeastPart.TAIL) : tag.getFloat(OLD_TAIL_DAMAGE_TAG));
        }
        entityData.set(BROKEN, breaks.mask());
        fled = tag.getBoolean(FLED_TAG);
        hunters.clear();
        tag.getList(HUNTERS_TAG, Tag.TAG_INT_ARRAY).forEach(player -> hunters.add(NbtUtils.loadUUID(player)));
        corpseTicks = tag.getInt(CORPSE_TAG);
        entityData.set(CORPSE, corpseTicks);
        carvings.load(tag);
        natural = tag.getBoolean(NATURAL_TAG);
        seen = tag.getLong(SEEN_TAG);
        settle(NbtUtils.readBlockPos(tag, HOME_TAG).orElse(null));
        reserved = tag.getBoolean(RESERVED_TAG);
        restsUntil = tag.getLong(RESTS_TAG);
        forContract = tag.getBoolean(CONTRACT_TAG);
        severedTail = tag.hasUUID(TAIL_TAG) ? tag.getUUID(TAIL_TAG) : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (move() != null || thought() != null) {
                stateTicks++;
            }
            steppingBefore = stepping;
            float turning = isAlive() ? Math.min(1, Math.abs(Mth.wrapDegrees(yBodyRot - yBodyRotO)) / TURN) : 0;
            stepping = Mth.approach(stepping, turning, 0.2f);
            steps += stepping;
        }
        placeParts();
    }

    /** Client side. How much it steps to turn on the spot, from 0 to 1. */
    public float stepping(float partialTick) {
        return Mth.lerp(partialTick, steppingBefore, stepping);
    }

    /** Client side. How far these steps are. */
    public float steps(float partialTick) {
        return steps + stepping * partialTick;
    }

    // Moves

    /** Starts this move at once. Server side. */
    public void begin(CorvalithMove next) {
        entityData.set(THOUGHT, 0);
        entityData.set(MOVE, next.ordinal() + 1);
        stateTicks = 0;
        reached.clear();
        leap = Vec3.ZERO;
        getNavigation().stop();
        switch (next) {
            case KICK -> playSound(SoundEvents.RAVAGER_ATTACK, 1, 1.5f);
            case SWEEP, STUMP_SWEEP -> playSound(SoundEvents.ENDER_DRAGON_FLAP, 1, 1.4f);
            case POUNCE -> playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.5f);
            case SHARDS -> playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.6f);
            case STAGGER, TOPPLE -> playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 1.3f);
        }
    }

    /** Takes a pause of this many ticks, or ends the current one with null. Server side. */
    public void think(@Nullable CorvalithThought thought, int ticks) {
        entityData.set(THOUGHT, thought == null ? 0 : thought.ordinal() + 1 | ticks << THOUGHT_LENGTH_SHIFT);
        stateTicks = 0;
        restTicks = 0;
        if (thought == CorvalithThought.LOOK_AROUND || thought == CorvalithThought.CATCH_BREATH) {
            playSound(SoundEvents.PARROT_AMBIENT, 1, 0.4f);
        }
    }

    int restTicks() {
        return restTicks;
    }

    private void rest() {
        last = move();
        entityData.set(MOVE, 0);
        CorvalithThought.Pause pause = last == null || getTarget() == null ? null
                : CorvalithThought.next(last, isLimping(), thoughtBefore, random::nextDouble);
        think(pause == null ? null : pause.thought(), pause == null ? 0 : pause.ticks());
        thoughtBefore = pause == null ? 0 : pause.ticks();
        restTicks = pause != null ? 0 : isLimping() ? REST_LIMPING : CorvalithThought.CHAIN_TICKS;
    }

    /** After the goals of the tick. A move always goes to its end, even when there is nobody left to aim at. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        live();
        if (isRemoved()) {
            return;
        }
        call();
        LivingEntity target = getTarget();
        if (target instanceof ServerPlayer hunter) {
            Recovery.engage(hunter);
        }
        if (thought() != null && stateTicks >= thoughtLength()) {
            think(null, 0);
        }
        CorvalithMove move = move();
        if (move == null) {
            return;
        }
        BeastMove rules = move.move();
        if (stateTicks >= rules.ticks()) {
            rest();
            return;
        }
        if (stateTicks < rules.lockFrom() && target != null) {
            face(target);
        }
        if (move == CorvalithMove.POUNCE) {
            leap(target);
        } else if (move == CorvalithMove.SHARDS) {
            crystals(rules);
        } else if (move == CorvalithMove.TOPPLE && stateTicks == 15) {
            thud();
        }
        if (stateTicks == rules.hitsFrom() && move != CorvalithMove.POUNCE && !move.isFall()) {
            playSound(move == CorvalithMove.SHARDS ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        }
        if (rules.isHitting(stateTicks)) {
            BeastBlows.strike(this, rules.scaled(getScale()), stateTicks, SHOULDER_HEIGHT * getScale(), reached,
                    (rules.heavy() ? damageSources().source(SparringDummy.CRUSHING) : damageSources().mobAttack(this)).typeHolder());
        }
    }

    /** Turns its whole body towards somebody, no faster than it can. */
    void face(LivingEntity target) {
        double x = target.getX() - getX(), z = target.getZ() - getZ();
        if (x * x + z * z > 1e-4) {
            setYRot(Mth.approachDegrees(getYRot(), direction(x, z), turnPerTick()));
            yBodyRot = getYRot();
        }
    }

    float turnPerTick() {
        return isFleeing() ? FLEEING_TURN : TURN;
    }

    private static float direction(double x, double z) {
        return (float) Math.toDegrees(Math.atan2(-x, z));
    }

    /** Where somebody is, in degrees from the front of its body. */
    public float angleTo(Entity target) {
        return Mth.wrapDegrees(direction(target.getX() - getX(), target.getZ() - getZ()) - getYRot());
    }

    /** Only the head turns, as far as the neck lets it. */
    void watch(LivingEntity target) {
        getLookControl().setLookAt(target, 9, 30);
    }

    /** Collisions and gravity stay the game's own. */
    private void leap(@Nullable LivingEntity target) {
        int flown = stateTicks - CorvalithMove.LEAP_TICK;
        if (flown == 0) {
            float scale = getScale();
            double distance = target == null ? 7 : Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ())) / scale;
            leap = Vec3.directionFromRotation(0, getYRot()).scale(CorvalithMove.leapStep(distance) * scale);
            setDeltaMovement(leap.x, CorvalithMove.LEAP_UP, leap.z);
            hasImpulse = true;
            playSound(SoundEvents.MACE_SMASH_GROUND, 1, 1.2f);
            Vec3 pushed = position(BeastPart.TAIL);
            burst(crumbs(BlockPos.containing(getX(), getY() - 0.2, getZ())), pushed.x, pushed.z, 25);
        } else if (flown > 0 && leap != Vec3.ZERO) {
            if (onGround() && flown > 2) {
                leap = Vec3.ZERO;
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 0.9f);
                burst(crumbs(BlockPos.containing(getX(), getY() - 0.2, getZ())), getX(), getZ(), 50);
            } else if (flown < CorvalithMove.LEAP_TICKS) {
                setDeltaMovement(leap.x, getDeltaMovement().y, leap.z);
            }
        }
    }

    /** Its whole weight falls on its side. */
    private void thud() {
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f);
        burst(crumbs(BlockPos.containing(getX(), getY() - 0.2, getZ())), getX(), getZ(), 60);
    }

    /** Sparks show where the crystals will come out, then they do. */
    private void crystals(BeastMove rules) {
        boolean burst = stateTicks == rules.hitsFrom();
        if (!burst && (stateTicks >= rules.hitsFrom() || stateTicks % 2 != 0)) {
            return;
        }
        for (int i = 0; i < (burst ? 40 : 6); i++) {
            double far = (3 + random.nextDouble() * (rules.zone().reach() - 3)) * getScale();
            double angle = (getYRot() + (random.nextDouble() * 2 - 1) * rules.zone().halfWidth()) * Mth.DEG_TO_RAD;
            double x = getX() - Math.sin(angle) * far, z = getZ() + Math.cos(angle) * far;
            if (burst) {
                burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), x, z, 5);
            } else {
                ((ServerLevel) level()).sendParticles(ParticleTypes.WITCH, x, getY() + 0.1, z, 1, 0, 0, 0, 0);
            }
        }
    }

    private ParticleOptions crumbs(BlockPos ground) {
        BlockState state = level().getBlockState(ground);
        return new BlockParticleOption(ParticleTypes.BLOCK, state.isAir() ? Blocks.DIRT.defaultBlockState() : state);
    }

    private void burst(ParticleOptions what, double x, double z, int count) {
        double wide = 0.45 * getScale();
        ((ServerLevel) level()).sendParticles(what, x, getY() + 0.3, z, count, wide, 0.4, wide, 0.2);
    }

    // Damage

    @Override
    public boolean hurt(CreaturePart<?> part, DamageSource source, float amount) {
        struck = part.target();
        try {
            return hurt(source, amount);
        } finally {
            struck = BeastPart.BODY;
        }
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        healthBefore = getHealth();
        super.actuallyHurt(source, amount);
    }

    /** Called once per hit with what it really took off. */
    @Override
    public void onDamageTaken(DamageContainer hit) {
        super.onDamageTaken(hit);
        if (hit.getNewDamage() <= 0) {
            return;
        }
        if (hit.getSource().getEntity() instanceof ServerPlayer hunter) {
            hunters.add(hunter.getUUID());
        }
        // Somebody on its territory hurts it: it does not turn its back.
        returnTicks = 0;
        Hunts.onStruck(this, hit.getSource(), Math.min(hit.getNewDamage(), healthBefore));
        if (!isDeadOrDying() && breaks.hurt(struck, hit.getNewDamage() * breaking(hit.getSource()))) {
            breakPart(struck);
        }
    }

    /** Only for the parts: a hunter with the skill for it does not hurt the beast more. */
    private static float breaking(DamageSource source) {
        return source instanceof Strike && source.getEntity() instanceof Player hunter ? Skills.value(hunter, SkillParameter.BREAKING) : 1;
    }

    private void breakPart(BeastPart part) {
        Vec3 at = part == BeastPart.TAIL ? toWorld(skeleton.tailEnd()) : position(part);
        entityData.set(BROKEN, breaks.mask());
        var crystal = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState());
        double wide = 0.5 * getScale();
        ((ServerLevel) level()).sendParticles(part.isLeg() ? new ItemParticleOption(ParticleTypes.ITEM, Beasts.FEATHER.toStack()) : crystal,
                at.x, at.y, at.z, 80, wide, wide, wide, 0.3);
        if (part.isLeg()) {
            playSound(SoundEvents.SHIELD_BREAK, 2, 0.5f);
            playSound(SoundEvents.TURTLE_EGG_BREAK, 2, 0.5f);
        } else {
            playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6f);
            playSound(SoundEvents.GLASS_BREAK, 1.5f, 0.7f);
        }
        if (part == BeastPart.TAIL) {
            CorvalithTail tail = CorvalithTail.fall(this, at);
            severedTail = tail.getUUID();
            Hunt reservedTo = Hunts.of(this);
            if (reservedTo != null) {
                tail.keepFor(reservedTo.hunters().keySet());
            }
        }
        share(part);
        hunt.stopFleeing();
        // Already on the ground, it stays there.
        if (move() != CorvalithMove.TOPPLE) {
            begin(part.isLeg() ? CorvalithMove.TOPPLE : CorvalithMove.STAGGER);
        }
    }

    /** Every hunter who hurt it, takes part in its hunt and is still there has their own part of it. What the tail gives is on the tail. */
    private void share(BeastPart part) {
        String name = part.isLeg() ? "leg" : Names.of(part);
        Component news = Component.translatable("message.wyverncraft.broken_" + name);
        Hunt reservedTo = Hunts.of(this);
        for (ServerPlayer hunter : ((ServerLevel) level()).players()) {
            if (hunters.contains(hunter.getUUID()) && (reservedTo == null || reservedTo.has(hunter.getUUID())) && hunter.isAlive() && hunter.distanceToSqr(this) < SHARES_WITHIN * SHARES_WITHIN) {
                if (part == BeastPart.TAIL) {
                    hunter.displayClientMessage(news, true);
                } else {
                    Rewards.give(hunter, this, Rewards.table("corvalith_" + name), news);
                }
            }
        }
    }

    /** It leaps for a living. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** The game would only look at the distance. See {@link #checkDespawn}. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // Territory and hunt

    @Override
    public BlockPos home() {
        return home == null ? blockPosition() : home;
    }

    private void settle(@Nullable BlockPos at) {
        home = at;
        if (at != null) {
            restrictTo(at, Territory.PATROL);
        }
    }

    /** It has given up a chase and goes home. */
    public boolean isReturning() {
        return returnTicks > 0;
    }

    public boolean isNatural() {
        return natural;
    }

    private boolean isWounded() {
        return getHealth() < getMaxHealth() || !hunters.isEmpty();
    }

    @Override
    public Engagement engagement() {
        return engagement;
    }

    @Override
    public boolean wasStruckBy(UUID player) {
        return hunters.contains(player);
    }

    @Override
    public boolean canBeReserved() {
        return level().getGameTime() >= restsUntil;
    }

    @Override
    public void setForContract() {
        forContract = true;
        reserved = true;
    }

    @Override
    public void wonBy(List<UUID> hunters) {
        carvings.keepFor(hunters);
        Carving.showToAll(this, this);
        if (severedTail != null && ((ServerLevel) level()).getEntity(severedTail) instanceof CorvalithTail tail) {
            tail.keepFor(hunters);
        }
    }

    /** Neither somebody who does not take part in its hunt nor somebody out of its territory. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && !isReturning() && (level().isClientSide || Hunts.mayFight(this, target));
    }

    /** Its place in the world, and who it fights. Server side. */
    private void live() {
        if (home == null) {
            settle(blockPosition());
        }
        if (tickCount % DWELLS_TICKS == 1) {
            Dwellers.of((ServerLevel) level()).see(this);
        }
        boolean hunted = Hunts.of(this) != null;
        if (reserved && !hunted) {
            if (forContract) {
                ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + getHeight() / 2, getZ(), 60, 1.5, 1.5, 1.5, 0.05);
                discard();
                return;
            }
            recover();
        }
        reserved = hunted;
        LivingEntity target = getTarget();
        double x = getX() - home.getX() - 0.5, z = getZ() - home.getZ() - 0.5;
        if (isReturning()) {
            returnTicks++;
            setTarget(null);
            if (Territory.isWithin(x, z, Territory.HOME)) {
                returnTicks = 0;
            } else if (returnTicks > Territory.STUCK_TICKS && !level().hasNearbyAlivePlayer(getX(), getY(), getZ(), Territory.UNSEEN_FROM)
                    && !level().hasNearbyAlivePlayer(home.getX(), home.getY(), home.getZ(), Territory.UNSEEN_FROM)) {
                moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                returnTicks = 0;
            }
        } else if (!Territory.isWithin(x, z, Territory.LIMIT) || Hub.isInside(this) && !Hub.isInside((ServerLevel) level(), home.getX(), home.getZ())
                || target instanceof Player player && !Hunts.isOnTerritory(this, player)) {
            goHome();
        } else if (target != null && !Hunts.mayFight(this, target)) {
            setTarget(null);
        } else if (target == null) {
            engagement.forget(level().getGameTime());
        }
    }

    private void goHome() {
        returnTicks = 1;
        setTarget(null);
        think(null, 0);
        getNavigation().stop();
    }

    /** Its hunters gave up. What is broken stays broken: they already have what it gave. */
    private void recover() {
        setHealth(getMaxHealth());
        fled = false;
        hunters.clear();
        engagement.clear();
        restsUntil = level().getGameTime() + Territory.REST_TICKS;
        goHome();
    }

    /** One that nobody hunts calls from time to time, and first when it appears, so that it can be found. */
    private void call() {
        if (natural && Appearing.calls(tickCount) && getTarget() == null && !isWounded()
                && !level().hasNearbyAlivePlayer(getX(), getY(), getZ(), Appearing.CALLS_FROM)) {
            // Heard from about 130 blocks, quieter with the distance.
            playSound(SoundEvents.PARROT_AMBIENT, 8, 0.45f);
            playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 6, 0.5f);
        }
    }

    /** Killed or taken away, not only unloaded. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level && !isRemoved()) {
            Dwellers.of(level).gone(this);
            Hunts.onLost(this);
        }
        super.remove(reason);
    }

    // Death

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel level) {
            entityData.set(MOVE, 0);
            entityData.set(THOUGHT, 0);
            Dwellers.of(level).gone(this);
            Hunts.onKilled(this);
            if (severedTail != null && level.getEntity(severedTail) instanceof CorvalithTail tail) {
                tail.ownerDied(CorvalithPoses.DEATH_TICKS + CORPSE_TICKS + FADE_TICKS);
            }
        }
    }

    /** The game removes a dead creature after a second. This one leaves its body. */
    @Override
    protected void tickDeath() {
        corpseTicks++;
        if (level().isClientSide || isRemoved()) {
            return;
        }
        if (corpseTicks == 29) {
            thud();
        }
        if (corpseTicks % CORPSE_SYNC_TICKS == 1) {
            entityData.set(CORPSE, corpseTicks);
        }
        if (corpseTicks >= CorvalithPoses.DEATH_TICKS + CORPSE_TICKS + FADE_TICKS) {
            remove(RemovalReason.KILLED);
        }
    }

    /** From 1 to 0 at the very end of the body. */
    public float opacity(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((CorvalithPoses.DEATH_TICKS + CORPSE_TICKS + FADE_TICKS - corpseTicks - partialTick) / FADE_TICKS, 0, 1) : 1;
    }

    /** Ticks since its death, for the light of its crystals. */
    public float corpseTicks(float partialTick) {
        return isDeadOrDying() ? corpseTicks + partialTick : 0;
    }

    /** Everything is on the body and on the tail. */
    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    /** On a body, the command takes it away. */
    @Override
    public void kill() {
        if (isDeadOrDying()) {
            remove(RemovalReason.KILLED);
        } else {
            super.kill();
        }
    }

    /** Peace removes the beast, not what is already dead. */
    @Override
    public void checkDespawn() {
        if (!isAlive()) {
            return;
        }
        super.checkDespawn();
        if (!natural || isRemoved()) {
            return;
        }
        long now = level().getGameTime();
        if (reserved || isWounded() || isPersistenceRequired() || level().hasNearbyAlivePlayer(getX(), getY(), getZ(), Appearing.NEAR)) {
            seen = now;
        } else if (Appearing.isForgotten(now, seen)) {
            discard();
        }
    }

    /** Nobody is pushed by a body. */
    @Override
    protected void pushEntities() {
        if (isAlive()) {
            super.pushEntities();
        }
    }

    @Override
    public boolean isCarvable() {
        return isDeadOrDying() && !isRemoved() && corpseTicks >= CorvalithPoses.DEATH_TICKS
                && corpseTicks < CorvalithPoses.DEATH_TICKS + CORPSE_TICKS;
    }

    @Override
    public List<AABB> carvingBoxes() {
        return Arrays.stream(parts).map(Entity::getBoundingBox).toList();
    }

    @Override
    public Carvings carvings() {
        return carvings;
    }

    @Override
    public ResourceKey<LootTable> carvingLoot() {
        return LOOT;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (isDeadOrDying()) {
            Carving.showTo(player, this, this);
        }
    }

    // Body

    /** The whole body turns at once, on both sides. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return 70;
    }

    /**
     * The pose of this moment, for the model and for what can be hit. The model adds the breath and the walk.
     *
     * @param headYaw   of the head from the body, in degrees, positive to the right
     * @param headPitch positive down
     */
    public void pose(float partialTick, float headYaw, float headPitch, float[] out) {
        CorvalithMove move = move();
        CorvalithThought thought = thought();
        float looks = 1;
        if (isDeadOrDying()) {
            CorvalithPoses.death(corpseTicks + partialTick, out);
            looks = 0;
        } else if (move != null) {
            float ticks = stateTicks + partialTick;
            CorvalithPoses.move(move, ticks, out);
            looks = Mth.clamp(Math.max(1 - ticks / 5, 1 - (move.move().ticks() - ticks) / 5), 0, 1);
        } else if (thought != null) {
            CorvalithPoses.thought(thought, stateTicks + partialTick, thoughtLength(), out);
        } else {
            Arrays.fill(out, 0);
        }
        out[CorvalithPoses.LOOK] -= Mth.wrapDegrees(headYaw) * looks;
        out[CorvalithPoses.NECK] += headPitch * 0.3f * looks;
        out[CorvalithPoses.HEAD] += headPitch * 0.7f * looks;
    }

    /** Degrees that the whole body has turned to the left during the sweep. */
    public float turned(float partialTick) {
        CorvalithMove move = move();
        return move == null || isDeadOrDying() ? 0 : (float) move.turn(stateTicks + partialTick);
    }

    private static WheelPart onWheel(BeastPart part, float angle, WheelPart.Fate fate) {
        return new WheelPart(Names.of(part), part.kind(), angle, fate);
    }

    @Override
    public List<WheelPart> wheel() {
        return WHEEL;
    }

    @Override
    public boolean isBroken(WheelPart part) {
        return Arrays.stream(BeastPart.values()).anyMatch(each -> Names.of(each).equals(part.name()) && isBroken(each));
    }

    /** The middle of what to aim at to hit this part, on both sides, whatever the beast is doing. */
    public Vec3 position(BeastPart part) {
        for (CreaturePart<?> box : parts) {
            if (box.target() == part) {
                return box.getBoundingBox().getCenter();
            }
        }
        throw new IllegalArgumentException(part.name());
    }

    private void placeParts() {
        float scale = getScale();
        if (scale != partsScale) {
            partsScale = scale;
            for (CreaturePart<?> part : parts) {
                part.resize(scale);
            }
        }
        pose(0, yHeadRot - yBodyRot, getXRot(), pose);
        skeleton.take(pose, turned(0));
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = toWorld(skeleton.middle(CorvalithSkeleton.BOXES.get(i), isTailBroken()));
            parts[i].setOldPosAndRot();
            parts[i].setPos(at.x, at.y - parts[i].getBbHeight() / 2, at.z);
        }
    }

    /** @param at from its feet, in blocks of the ordinary one: to the left, up, forward */
    private Vec3 toWorld(Vector3f at) {
        double sin = Math.sin(getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(getYRot() * Mth.DEG_TO_RAD);
        return new Vec3(at.x * cos - at.z * sin, at.y, at.x * sin + at.z * cos).scale(getScale()).add(position());
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        placeParts();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) {
            parts[i].setId(id + i + 1);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    /** Players aim at the parts. */
    @Override
    public boolean isPickable() {
        return false;
    }

    /** The head and the tail go well out of the box, and the crest above the head. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB all = getBoundingBox();
        for (CreaturePart<?> part : parts) {
            all = all.minmax(part.getBoundingBox());
        }
        return all.inflate(1.8 * getScale());
    }

    // Voice

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PARROT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(SoundEvents.RAVAGER_STEP, 0.3f, 1.4f);
    }

    @Override
    public float getVoicePitch() {
        return 0.45f + random.nextFloat() * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return 1.5f;
    }
}
