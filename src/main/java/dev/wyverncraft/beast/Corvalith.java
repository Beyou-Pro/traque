package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BeastThought.Pause;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithThought;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A tall raven on two legs, with a crest and a tail of crystal. Fast, and always ready to run rather than to die. Its tail
 * carries its leaps and its crystals: once cut, only the legs are left. {@link CorvalithBody} says what it is made of.
 */
public final class Corvalith extends GreatBeast<CorvalithMove, CorvalithThought> {
    private static final ParticleOptions CRYSTAL = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState());
    private static final int THUD_TICK = 15, LAST_THUD_TICK = 29;
    private static final String PARTS_TAG = "PartDamage", OLD_TAIL_BROKEN_TAG = "TailBroken", OLD_TAIL_DAMAGE_TAG = "TailDamage";

    /** Where the pounce carries it in one tick, until it lands. */
    private Vec3 leap = Vec3.ZERO;

    public Corvalith(EntityType<? extends Corvalith> type, Level level) {
        super(type, level, CorvalithBody.SPECIES);
        xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attributes(500, 0.27);
    }

    public boolean isTailBroken() {
        return isBroken(CorvalithBody.TAIL);
    }

    @Override
    public boolean isLimping() {
        return isTailBroken() || isBroken(CorvalithBody.LEFT_LEG) || isBroken(CorvalithBody.RIGHT_LEG);
    }

    /** Before 0.12.0 only the tail could break. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(OLD_TAIL_DAMAGE_TAG)) {
            tag = tag.copy();
            CompoundTag damage = tag.getCompound(PARTS_TAG);
            damage.putFloat(CorvalithBody.TAIL.name(),
                    tag.getBoolean(OLD_TAIL_BROKEN_TAG) ? CorvalithBody.TAIL.strength() : tag.getFloat(OLD_TAIL_DAMAGE_TAG));
            tag.put(PARTS_TAG, damage);
        }
        super.readAdditionalSaveData(tag);
    }

    // Moves

    @Override
    protected boolean suits(CorvalithMove move, double distance, double angle, boolean turnsFirst) {
        return move.suits(distance, angle, isTailBroken(), turnsFirst);
    }

    @Nullable
    @Override
    protected Pause<CorvalithThought> pauseAfter(CorvalithMove move, int before) {
        return CorvalithThought.next(move, isLimping(), before, random::nextDouble);
    }

    @Override
    public void think(@Nullable CorvalithThought thought, int ticks) {
        super.think(thought, ticks);
        if (thought == CorvalithThought.LOOK_AROUND || thought == CorvalithThought.CATCH_BREATH) {
            playSound(SoundEvents.PARROT_AMBIENT, 1, 0.4f);
        }
    }

    @Override
    protected void act(CorvalithMove move, int tick, @Nullable LivingEntity target) {
        if (tick == 0) {
            leap = Vec3.ZERO;
            announce(move);
            return;
        }
        BeastMove rules = move.move();
        switch (move) {
            case POUNCE -> leap(tick - CorvalithMove.LEAP_TICK, target);
            case SHARDS -> crystals(rules, tick);
            case TOPPLE -> {
                if (tick == THUD_TICK) {
                    thud();
                }
            }
            default -> {}
        }
        if (tick == rules.hitsFrom() && move != CorvalithMove.POUNCE && !move.isFall()) {
            playSound(move == CorvalithMove.SHARDS ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        }
    }

    private void announce(CorvalithMove move) {
        switch (move) {
            case KICK -> playSound(SoundEvents.RAVAGER_ATTACK, 1, 1.5f);
            case SWEEP, STUMP_SWEEP -> playSound(SoundEvents.ENDER_DRAGON_FLAP, 1, 1.4f);
            case POUNCE -> playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.5f);
            case SHARDS -> playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.6f);
            case STAGGER, TOPPLE -> playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 1.3f);
        }
    }

    /** Collisions and gravity stay the game's own. {@code flown}: ticks since it left the ground. */
    private void leap(int flown, @Nullable LivingEntity target) {
        if (flown == 0) {
            float scale = getScale();
            double distance = target == null ? 7 : Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ())) / scale;
            leap = Vec3.directionFromRotation(0, getYRot()).scale(CorvalithMove.leapStep(distance) * scale);
            setDeltaMovement(leap.x, CorvalithMove.LEAP_UP, leap.z);
            hasImpulse = true;
            playSound(SoundEvents.MACE_SMASH_GROUND, 1, 1.2f);
            Vec3 pushed = position(CorvalithBody.TAIL);
            dust(pushed.x, pushed.z, 25);
        } else if (flown > 0 && leap != Vec3.ZERO) {
            if (onGround() && flown > 2) {
                leap = Vec3.ZERO;
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 0.9f);
                dust(getX(), getZ(), 50);
            } else if (flown < CorvalithMove.LEAP_TICKS) {
                setDeltaMovement(leap.x, getDeltaMovement().y, leap.z);
            }
        }
    }

    /** Its whole weight falls on its side. */
    private void thud() {
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f);
        dust(getX(), getZ(), 60);
    }

    /** Sparks show where the crystals will come out, then they do. */
    private void crystals(BeastMove rules, int tick) {
        boolean burst = tick == rules.hitsFrom();
        if (!burst && (tick >= rules.hitsFrom() || tick % 2 != 0)) {
            return;
        }
        for (int i = 0; i < (burst ? 40 : 6); i++) {
            double far = (3 + random.nextDouble() * (rules.zone().reach() - 3)) * getScale();
            double angle = (getYRot() + (random.nextDouble() * 2 - 1) * rules.zone().halfWidth()) * Mth.DEG_TO_RAD;
            double x = getX() - Math.sin(angle) * far, z = getZ() + Math.cos(angle) * far;
            if (burst) {
                burst(CRYSTAL, x, z, 5);
            } else {
                ((ServerLevel) level()).sendParticles(ParticleTypes.WITCH, x, getY() + 0.1, z, 1, 0, 0, 0, 0);
            }
        }
    }

    // Wounds

    @Override
    protected void onBroken(BeastPart part, Vec3 at) {
        boolean leg = part.kind().equals(BodyPart.LEG);
        double wide = 0.5 * getScale();
        ((ServerLevel) level()).sendParticles(leg ? new ItemParticleOption(ParticleTypes.ITEM, Beasts.FEATHER.toStack()) : CRYSTAL,
                at.x, at.y, at.z, 80, wide, wide, wide, 0.3);
        if (leg) {
            playSound(SoundEvents.SHIELD_BREAK, 2, 0.5f);
            playSound(SoundEvents.TURTLE_EGG_BREAK, 2, 0.5f);
        } else {
            playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6f);
            playSound(SoundEvents.GLASS_BREAK, 1.5f, 0.7f);
        }
    }

    @Override
    protected Daze<CorvalithMove> daze() {
        return new Daze<>(CorvalithMove.TOPPLE, 40, 66);
    }

    /** Already on the ground, it stays there. */
    @Nullable
    @Override
    protected CorvalithMove whenBroken(BeastPart part) {
        return move() == CorvalithMove.TOPPLE ? null : part.kind().equals(BodyPart.LEG) ? CorvalithMove.TOPPLE : CorvalithMove.STAGGER;
    }

    @Override
    protected void dying(int tick) {
        if (tick == LAST_THUD_TICK) {
            thud();
        }
    }

    /** It leaps for a living. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // Voice

    @Override
    protected void call() {
        playSound(SoundEvents.PARROT_AMBIENT, 8, 0.45f);
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 6, 0.5f);
    }

    @Override
    protected void flees() {
        playSound(SoundEvents.PARROT_HURT, 2, 0.5f);
    }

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
