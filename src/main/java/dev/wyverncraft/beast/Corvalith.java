package dev.wyverncraft.beast;

import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.vitals.Recovery;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * A tall raven on two legs, with a crest and a tail of crystal. Fast, and always ready to run rather than to die. Its tail
 * carries its leaps and its crystals: once broken, only the legs are left.
 */
public final class Corvalith extends Monster implements CreaturePart.Owner {
    /** How much bigger than its geometry it is. Drawn and hit alike. */
    public static final float SCALE = 1.25f;
    /** Damage that breaks the tail. */
    public static final float TAIL_STRENGTH = 130;
    /** Below this share of its health it runs away, once. */
    private static final float FLEES_BELOW = 0.3f;
    private static final int FLEE_TICKS = 120;

    private static final double WALK = 1, RUN = 1.5, FLEE = 1.7, LIMP = 0.75;
    private static final double RUNS_FROM = 7, STOPS_AT = 2.6;
    private static final float TURN_PER_TICK = 9;
    private static final double SHOULDER_HEIGHT = 1.8;

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TAIL_BROKEN = SynchedEntityData.defineId(Corvalith.class, EntityDataSerializers.BOOLEAN);
    private static final String TAIL_BROKEN_TAG = "TailBroken", TAIL_DAMAGE_TAG = "TailDamage", FLED_TAG = "Fled";
    private static final CorvalithMove[] MOVES = CorvalithMove.values();

    // Centres of the parts: up, forward. In blocks, before the scale.
    private static final double[] HEAD_AT = {2.4, 1.6}, BODY_AT = {1.55, 0.1}, LEGS_AT = {0.45, 0}, TAIL_AT = {1.3, -1.1}, TIP_AT = {0.95, -2.1};
    /** The tip while the crystals are in the ground. */
    private static final double[] PLANTED_AT = {0.3, -1.5};

    private final CreaturePart<Corvalith> head = new CreaturePart<>(this, BodyPart.HEAD, 1.1f, 1);
    private final CreaturePart<Corvalith> body = new CreaturePart<>(this, BodyPart.BODY, 1.6f, 1.5f);
    private final CreaturePart<Corvalith> legs = new CreaturePart<>(this, BodyPart.LEG, 1.4f, 1.1f);
    private final CreaturePart<Corvalith> tail = new CreaturePart<>(this, BodyPart.TAIL, 1.1f, 1.1f);
    private final CreaturePart<Corvalith> tip = new CreaturePart<>(this, BodyPart.TAIL, 1.2f, 1.2f);
    private final CreaturePart<?>[] parts = {head, body, legs, tail, tip};
    /** The part being hurt right now. */
    private BodyPart struck = BodyPart.BODY;

    /** Since the move began, or since the last one ended. */
    private int moveTicks;

    // Server only
    @Nullable
    private CorvalithMove last;
    private float tailDamage;
    private boolean fled;
    private int fleeTicks;
    private Vec3 leap = Vec3.ZERO;
    private final IntSet touched = new IntOpenHashSet();

    public Corvalith(EntityType<? extends Corvalith> type, Level level) {
        super(type, level);
        xpReward = 40;
        // Both sides must give the parts the same ids, so they follow the one of the beast.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // State

    /** The current move, or null between two of them. */
    @Nullable
    public CorvalithMove move() {
        int move = entityData.get(MOVE);
        return move > 0 && move <= MOVES.length ? MOVES[move - 1] : null;
    }

    /** Ticks since the current move began, 0 without one. */
    public float moveTicks(float partialTick) {
        return move() == null ? 0 : moveTicks + partialTick;
    }

    public boolean isTailBroken() {
        return entityData.get(TAIL_BROKEN);
    }

    public boolean isFleeing() {
        return fleeTicks > 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0).define(TAIL_BROKEN, false);
    }

    /** Clients count the ticks from the moment they learn about the move. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key) && level().isClientSide) {
            moveTicks = 0;
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(TAIL_BROKEN_TAG, isTailBroken());
        tag.putFloat(TAIL_DAMAGE_TAG, tailDamage);
        tag.putBoolean(FLED_TAG, fled);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(TAIL_BROKEN, tag.getBoolean(TAIL_BROKEN_TAG));
        tailDamage = tag.getFloat(TAIL_DAMAGE_TAG);
        fled = tag.getBoolean(FLED_TAG);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && move() != null) {
            moveTicks++;
        }
        placeParts();
    }

    // Moves

    /** Starts this move at once. Server side. */
    public void begin(CorvalithMove next) {
        entityData.set(MOVE, next.ordinal() + 1);
        moveTicks = 0;
        touched.clear();
        leap = Vec3.ZERO;
        getNavigation().stop();
        switch (next) {
            case KICK -> playSound(SoundEvents.RAVAGER_ATTACK, 1, 1.5f);
            case SWEEP, STUMP_SWEEP -> playSound(SoundEvents.ENDER_DRAGON_FLAP, 1, 1.4f);
            case POUNCE -> playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.5f);
            case SHARDS -> playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.6f);
            case STAGGER -> playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 1.3f);
        }
    }

    private void rest() {
        last = move();
        entityData.set(MOVE, 0);
        moveTicks = 0;
    }

    /** After the goals of the tick. A move always goes to its end, even when there is nobody left to aim at. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        moveTicks++;
        LivingEntity target = getTarget();
        if (target instanceof ServerPlayer hunter) {
            Recovery.engage(hunter);
        }
        CorvalithMove move = move();
        if (move == null) {
            return;
        }
        BeastMove rules = move.move();
        if (moveTicks >= rules.ticks()) {
            rest();
            return;
        }
        if (moveTicks < rules.lockFrom() && target != null) {
            face(target);
        }
        if (move == CorvalithMove.POUNCE) {
            leap(target);
        } else if (move == CorvalithMove.SHARDS) {
            crystals(rules);
        }
        if (moveTicks == rules.hitsFrom() && move != CorvalithMove.POUNCE && move != CorvalithMove.STAGGER) {
            playSound(move == CorvalithMove.SHARDS ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        }
        if (rules.isHitting(moveTicks)) {
            BeastBlows.strike(this, rules, moveTicks, SHOULDER_HEIGHT, touched,
                    (rules.heavy() ? damageSources().source(SparringDummy.CRUSHING) : damageSources().mobAttack(this)).typeHolder());
        }
    }

    private void face(LivingEntity target) {
        double x = target.getX() - getX(), z = target.getZ() - getZ();
        if (x * x + z * z > 1e-4) {
            setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-x, z)), TURN_PER_TICK));
            setYHeadRot(getYRot());
            yBodyRot = getYRot();
        }
    }

    /** Collisions and gravity stay the game's own. */
    private void leap(@Nullable LivingEntity target) {
        int flown = moveTicks - CorvalithMove.LEAP_TICK;
        if (flown == 0) {
            double distance = target == null ? 6 : Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ()));
            leap = Vec3.directionFromRotation(0, getYRot()).scale(CorvalithMove.leapStep(distance));
            setDeltaMovement(leap.x, CorvalithMove.LEAP_UP, leap.z);
            hasImpulse = true;
            playSound(SoundEvents.MACE_SMASH_GROUND, 1, 1.2f);
            Vec3 pushed = at(TIP_AT);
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

    /** Sparks show where the crystals will come out, then they do. */
    private void crystals(BeastMove rules) {
        boolean burst = moveTicks == rules.hitsFrom();
        if (!burst && (moveTicks >= rules.hitsFrom() || moveTicks % 2 != 0)) {
            return;
        }
        for (int i = 0; i < (burst ? 40 : 6); i++) {
            double far = 2 + random.nextDouble() * (rules.zone().reach() - 2);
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
        ((ServerLevel) level()).sendParticles(what, x, getY() + 0.3, z, count, 0.35, 0.4, 0.35, 0.2);
    }

    /** Follows its target, chooses its attacks, and runs away when it goes badly. */
    private final class HuntGoal extends Goal {
        HuntGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return move() != null || target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            fleeTicks = 0;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (move() != null || target == null) {
                return;
            }
            if (!fled && getHealth() < getMaxHealth() * FLEES_BELOW) {
                fled = true;
                fleeTicks = FLEE_TICKS;
                getNavigation().stop();
                playSound(SoundEvents.PARROT_HURT, 2, 0.5f);
            }
            if (fleeTicks > 0) {
                fleeTicks--;
                flee(target);
                return;
            }
            double distance = Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ()));
            getLookControl().setLookAt(target, 20, 30);
            if (distance > STOPS_AT) {
                if (tickCount % 5 == 0 || getNavigation().isDone()) {
                    getNavigation().moveTo(target, (distance > RUNS_FROM ? RUN : WALK) * (isTailBroken() ? LIMP : 1));
                }
            } else {
                getNavigation().stop();
                face(target);
            }
            int rest = isTailBroken() ? CorvalithMove.REST_TICKS_BROKEN : CorvalithMove.REST_TICKS;
            if (moveTicks >= rest && onGround() && Math.abs(target.getY() - getY()) < 3 && getSensing().hasLineOfSight(target)) {
                double x = target.getX() - getX(), z = target.getZ() - getZ();
                double angle = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-x, z)) - getYRot());
                CorvalithMove next = CorvalithMove.choose(distance, angle, isTailBroken(), last, random.nextDouble());
                if (next != null) {
                    begin(next);
                }
            }
        }

        private void flee(LivingEntity target) {
            if (getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(Corvalith.this, 16, 7, target.position());
                if (away != null) {
                    getNavigation().moveTo(away.x, away.y, away.z, FLEE * (isTailBroken() ? LIMP : 1));
                }
            }
        }
    }

    // Damage

    @Override
    public boolean hurt(BodyPart part, DamageSource source, float amount) {
        struck = part;
        try {
            return hurt(source, amount);
        } finally {
            struck = BodyPart.BODY;
        }
    }

    /** Called once per hit with what it really took off. */
    @Override
    public void onDamageTaken(DamageContainer hit) {
        super.onDamageTaken(hit);
        if (struck == BodyPart.TAIL && !isTailBroken() && hit.getNewDamage() > 0) {
            tailDamage += hit.getNewDamage() * breaking(hit.getSource());
            if (tailDamage >= TAIL_STRENGTH && !isDeadOrDying()) {
                breakTail();
            }
        }
    }

    /** Only for the tail: a hunter with the skill for it does not hurt the beast more. */
    private static float breaking(DamageSource source) {
        return source instanceof Strike && source.getEntity() instanceof Player hunter ? Skills.value(hunter, SkillParameter.BREAKING) : 1;
    }

    private void breakTail() {
        entityData.set(TAIL_BROKEN, true);
        Vec3 at = at(TIP_AT);
        ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()),
                at.x, at.y, at.z, 80, 0.5, 0.5, 0.5, 0.3);
        playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6f);
        playSound(SoundEvents.GLASS_BREAK, 1.5f, 0.7f);
        spawnAtLocation(new ItemStack(Items.AMETHYST_SHARD, 3));
        fleeTicks = 0;
        begin(CorvalithMove.STAGGER);
    }

    /** It leaps for a living. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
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
        return 50;
    }

    private void placeParts() {
        CorvalithMove move = move();
        boolean planted = move == CorvalithMove.SHARDS && moveTicks >= move.move().hitsFrom() && moveTicks < move.move().hitsFrom() + 16;
        place(head, HEAD_AT);
        place(body, BODY_AT);
        place(legs, LEGS_AT);
        place(tail, TAIL_AT);
        place(tip, planted ? PLANTED_AT : TIP_AT);
    }

    private void place(CreaturePart<?> part, double[] centre) {
        Vec3 at = at(centre);
        part.setOldPosAndRot();
        part.setPos(at.x, at.y - part.getBbHeight() / 2, at.z);
    }

    /** @param centre up, forward */
    private Vec3 at(double[] centre) {
        CorvalithMove move = move();
        double yaw = (getYRot() - (move == null ? 0 : move.turn(moveTicks))) * Mth.DEG_TO_RAD, forward = centre[1] * SCALE;
        return new Vec3(getX() - Math.sin(yaw) * forward, getY() + centre[0] * SCALE, getZ() + Math.cos(yaw) * forward);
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

    /** The head and the tail go well out of the box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(3, 1.5, 3);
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
