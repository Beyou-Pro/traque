package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.GalevoltCharge;
import dev.wyverncraft.beast.rules.GalevoltMind;
import dev.wyverncraft.beast.rules.GalevoltMove;
import dev.wyverncraft.beast.rules.GalevoltTemper;
import dev.wyverncraft.beast.rules.KeyFrames;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.damage.Names;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A golden wyvern that lives on lightning. It fights on the ground and from the sky, and what it holds of lightning makes it stronger, up to a great
 * discharge that leaves it exhausted. {@link GalevoltBody} says what it is made of, {@link GalevoltHunt} decides what it does.
 */
public final class Galevolt extends GreatBeast<GalevoltMove, BeastThought> {
    /** Its state as clients know it. The tempo is the rage that the current move began with: it keeps it to its end. */
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Galevolt.class, EntityDataSerializers.INT);
    private static final int AIRBORNE = 1, ENRAGED = 1 << 1, TEMPO = 1 << 2, OVERCHARGED = 1 << 3;
    private static final EntityDataAccessor<Integer> CHARGE = SynchedEntityData.defineId(Galevolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> BEAM_END = SynchedEntityData.defineId(Galevolt.class, EntityDataSerializers.VECTOR3);

    private static final String CHARGE_TAG = "Charge", TEMPER_TAG = "Temper", MET_TAG = "Met", AIRBORNE_TAG = "Airborne";

    // In blocks of an ordinary one, and per tick
    private static final double RUSH = 0.85, SWOOPS = 0.95, LEAPS_HIGH = 5, LANDS_BEFORE = 2.5, HOLDS_AT = 4.5, HOVERS_LOW = 0.6;
    private static final double BEAM_RADIUS = 0.9, ULTIMATE_RADIUS = 2.5, BURSTS_WITHIN = 2;
    /** Degrees: what the beam can do besides the body. */
    private static final float BEAM_ASIDE = 20;
    private static final double ROARS_WITHIN = 11;
    private static final int ROAR_SLOWS = 40, SHOCK_SLOWS = 40;
    /** Share of its health that it can lose in one flight before it falls. */
    private static final float SHOT_DOWN = 0.08f;
    /** Its head and its body take this much more while it is exhausted. */
    private static final float EXPOSED = 1.3f;
    /** While it gathers its beam: when lightning falls on it, as shares of its preparation, and ticks between two crackles. The great one draws more. */
    private static final float[] BOLTS = {0.1f, 0.45f, 0.8f}, ULTIMATE_BOLTS = {0.05f, 0.25f, 0.45f, 0.65f, 0.8f, 0.92f};
    private static final int CRACKLES = 9;
    /** Its storm stays this long after the end of its beam. */
    private static final int STORM_STAYS = 10 * 20;
    private static final int DRAG_CHECK = 5, DEPOSIT_EVERY = 60;
    /** Nothing below it further than this counts as ground. */
    private static final double DEEP = 48;
    private static final float FLIGHT_TURN = 5;

    private final PoseEasing easing = new PoseEasing(GalevoltPoses.SIZE);
    /** What its flight looks like, from its movement, on both sides: the arguments of {@link GalevoltPoses#fly}, then its organs, then its charge. */
    private static final int AMOUNT = 0, BEATS = 1, EFFORT = 2, SPEED = 3, BANK = 4, ORGANS = 5, GLOW = 6;
    private final float[] looks = new float[7], looked = new float[7];

    // Server only
    private final GalevoltHunt hunt = new GalevoltHunt(this);
    private final GalevoltMind mind = new GalevoltMind();
    private final GalevoltTemper temper = new GalevoltTemper();
    private final GalevoltCharge charge = new GalevoltCharge();
    private final Reached reached = new Reached();
    private boolean roars, met;
    /** It gave everything in its great beam: it lands, then rests. */
    private boolean spent;
    private Vec3 from = Vec3.ZERO, aim = Vec3.ZERO, beam = Vec3.ZERO, glide = Vec3.ZERO, was = Vec3.ZERO;
    /** Lost in the current flight. */
    private float wounds;
    private int dragged;
    @Nullable
    private ServerPlayer caught;

    public Galevolt(EntityType<? extends Galevolt> type, Level level) {
        super(type, level, GalevoltBody.SPECIES);
        xpReward = 80;
        huntWith(hunt);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attributes(800, 0.3);
    }

    /** The goals look at how far it sees when they are made. */
    @Override
    protected void registerGoals() {
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(GalevoltConfig.detection());
        super.registerGoals();
    }

    // State

    private boolean is(int bit) {
        return (entityData.get(STATE) & bit) != 0;
    }

    private void set(int bit, boolean on) {
        int state = entityData.get(STATE);
        entityData.set(STATE, on ? state | bit : state & ~bit);
    }

    /** On both sides. */
    public boolean isAirborne() {
        return is(AIRBORNE);
    }

    /** From 0 to 1, on both sides. */
    public float charge(float partialTick) {
        return level().isClientSide ? Mth.lerp(partialTick, looked[GLOW], looks[GLOW]) : (float) charge.held() / GalevoltCharge.MOST;
    }

    public boolean isEnraged() {
        return is(ENRAGED);
    }

    /** The tick of the current move, in the ordinary rhythm. 0 without one. */
    public float moment(float partialTick) {
        GalevoltMove move = move();
        if (move == null) {
            return 0;
        }
        float ticks = Math.max(0, stateTicks() + partialTick);
        return Math.min(move.move().ticks(), move == GalevoltMove.EXHAUSTED ? ticks / (float) GalevoltConfig.recovery() : move.moment(ticks, is(TEMPO)));
    }

    /** From 0 to 1, how much lightning it has gathered for its beam. On both sides. */
    public float gathers(float partialTick) {
        GalevoltMove move = move();
        return move == null || !isAlive() ? 0 : move.gathers(moment(partialTick));
    }

    /** Client side. Where its beam goes in the world, or null when there is none now. It starts from the bone {@code horn_focus}. */
    @Nullable
    public Vec3 beamEnd() {
        GalevoltMove move = move();
        float now = moment(0);
        return move != null && move.isBeam() && isAlive() && now >= move.move().hitsFrom() && now <= move.move().hitsTo()
                ? beamEnds() : null;
    }

    /** Where its last beam ends. */
    public Vec3 beamEnds() {
        return new Vec3(entityData.get(BEAM_END));
    }

    /** Where the beam leaves it, in the world. */
    public Vec3 beamStart() {
        return find(new BeastPart.Point("horn_focus", 0, 0, 0));
    }

    /** Server side. */
    public GalevoltCharge.Level chargeLevel() {
        return charge.level(GalevoltConfig.thresholds());
    }

    /** What holds its lightning around it has just been destroyed. Server side. */
    public void loseCharge(int amount) {
        charge.lose(amount);
    }

    GalevoltMind mind() {
        return mind;
    }

    boolean isSpent() {
        return spent;
    }

    boolean wantsToRoar() {
        return roars || !met;
    }

    int brokenWings() {
        return (isBroken(GalevoltBody.LEFT_WING) ? 1 : 0) + (isBroken(GalevoltBody.RIGHT_WING) ? 1 : 0);
    }

    private int brokenParts() {
        return (int) species().parts().stream().filter(this::isBroken).count();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, 0).define(CHARGE, 0).define(BEAM_END, new Vector3f());
    }

    @Override
    protected void leaves(float[] held) {
        easing.leaves(held);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(CHARGE_TAG, (int) charge.held());
        tag.putIntArray(TEMPER_TAG, temper.save());
        tag.putBoolean(MET_TAG, met);
        tag.putBoolean(AIRBORNE_TAG, isAirborne());
    }

    /** Saved in the sky it is still there. Saved in the middle of a leap, it falls back. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        charge.broken(brokenParts());
        charge.hold(tag.getInt(CHARGE_TAG));
        temper.load(tag.getIntArray(TEMPER_TAG));
        met = tag.getBoolean(MET_TAG);
        set(AIRBORNE, tag.getBoolean(AIRBORNE_TAG) && isAlive());
        setNoGravity(isAirborne() || tag.getBoolean("NoAI") && isNoGravity());
        share();
    }

    /** What clients see of its rules. */
    private void share() {
        entityData.set(CHARGE, (int) charge.held());
        set(ENRAGED, temper.isEnraged());
        set(OVERCHARGED, chargeLevel() == GalevoltCharge.Level.OVERCHARGED);
    }

    @Override
    public void tick() {
        super.tick();
        easing.tick();
        look();
        if (level().isClientSide && isAlive()) {
            sparks();
        }
    }

    /** From how it moves. The parts follow its pose: this happens on both sides. */
    private void look() {
        System.arraycopy(looks, 0, looked, 0, looks.length);
        double along = Math.hypot(getX() - xo, getZ() - zo), up = getY() - yo;
        looks[AMOUNT] = Mth.approach(looks[AMOUNT], isAirborne() ? 1 : 0, 0.1f);
        looks[EFFORT] = ease(EFFORT, Mth.clamp(Math.max(1 - along / 0.45, 0.25 + up * 4), 0, 1));
        looks[SPEED] = ease(SPEED, Mth.clamp(along / 0.5, 0, 1));
        looks[BANK] = ease(BANK, Mth.clamp(Mth.wrapDegrees(yRotO - getYRot()) * 7 * looks[SPEED], -35, 35));
        looks[BEATS] += Mth.TWO_PI / Mth.lerp(looks[EFFORT], 44, 18);
        looks[ORGANS] = Mth.approach(looks[ORGANS], is(OVERCHARGED) && isAlive() ? 1 : 0, 0.05f);
        looks[GLOW] = Mth.approach(looks[GLOW], isAlive() ? entityData.get(CHARGE) / (float) GalevoltCharge.MOST : 0, 0.02f);
    }

    private float ease(int what, double wanted) {
        return Mth.lerp(0.15f, looks[what], (float) wanted);
    }

    /** Client side. Few of them: more as it charges, and where its beam grows. */
    private void sparks() {
        GalevoltMove move = move();
        float held = looks[GLOW], now = moment(0);
        float gathers = gathers(0);
        if (gathers > 0 && now < move.move().hitsFrom()) {
            // Drawn from all around to its horns, more and more.
            Vec3 focus = beamStart();
            for (int i = 0; i < 1 + gathers * 5; i++) {
                Vec3 away = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale((2 + random.nextDouble() * 3) * getScale());
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, focus.x + away.x, focus.y + away.y, focus.z + away.z, -away.x * 0.15, -away.y * 0.15, -away.z * 0.15);
            }
        }
        Vec3 end = beamEnd();
        if (end != null) {
            spark(end, 1);
            spark(end, 1);
        }
        int every = is(OVERCHARGED) ? 1 : held >= 0.6f ? 3 : held >= 0.25f ? 7 : 0;
        if (every > 0 && tickCount % every == 0) {
            var boxes = getParts();
            spark(boxes[random.nextInt(boxes.length)].getBoundingBox().getCenter(), 1.2);
        }
    }

    private void spark(Vec3 at, double wide) {
        level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x + (random.nextDouble() - 0.5) * 2 * wide, at.y + (random.nextDouble() - 0.5) * 2 * wide,
                at.z + (random.nextDouble() - 0.5) * 2 * wide, (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.3);
    }

    // Each tick. All that follows is on the server.

    @Override
    protected void customServerAiStep() {
        setAggressive(getTarget() != null);
        if (temper.tick(getHealth() / getMaxHealth())) {
            roars = true;
        }
        charges();
        share();
        hunt.live();
        super.customServerAiStep();
        if (isDirected() && isAirborne() && move() == null) {
            hover(0);
        }
    }

    private void charges() {
        charge.tick();
        double gain = GalevoltConfig.chargeGain();
        if (getTarget() != null) {
            charge.gain(GalevoltCharge.FIGHT * gain);
        }
        if (BeastStorm.isNatural((ServerLevel) level()) && level().canSeeSky(blockPosition().above())) {
            charge.gain(GalevoltCharge.STORM * gain);
        }
        if (tickCount % DRAG_CHECK == 0) {
            if (!isAirborne() && onGround() && position().subtract(was).horizontalDistance() > 0.05 * DRAG_CHECK) {
                drag(find(new BeastPart.Point("tail_3", 0, 0, 0)));
            }
            was = position();
        }
    }

    /** Its tail follows it over the sand. */
    private void drag(Vec3 at) {
        BlockPos sand = sand(at);
        if (sand == null) {
            return;
        }
        charge.gain(GalevoltCharge.SAND * DRAG_CHECK * GalevoltConfig.chargeGain());
        dragged += DRAG_CHECK;
        if (dragged >= DEPOSIT_EVERY) {
            deposit(sand);
        }
    }

    /** A blow that scrapes the ground there. */
    private void scrape(Vec3 at) {
        BlockPos sand = sand(at);
        if (sand != null) {
            charge.gain(GalevoltCharge.SAND_BLOW * GalevoltConfig.chargeGain());
            deposit(sand);
        }
    }

    private void deposit(BlockPos sand) {
        if (charge.held() >= GalevoltConfig.thresholds().charging() && GalevoltConfig.leavesDeposits()) {
            dragged = 0;
            Fulgurite.leave((ServerLevel) level(), sand, random);
        }
    }

    /** The block of sand at its level there, or null. */
    @Nullable
    private BlockPos sand(Vec3 at) {
        BlockPos ground = BlockPos.containing(at.x, getY() - 0.2, at.z);
        return level().getBlockState(ground).is(BlockTags.SAND) ? ground : null;
    }

    // Flight

    /** Leaves or joins the ground. */
    private void setAirborne(boolean airborne) {
        set(AIRBORNE, airborne);
        setNoGravity(airborne);
        glide = airborne ? getDeltaMovement() : Vec3.ZERO;
        wounds = 0;
        if (airborne) {
            getNavigation().stop();
        }
    }

    /** Nothing above it, nor around it but the relief. */
    boolean hasOpenSky() {
        for (int i = 0; i < 5; i++) {
            int x = getBlockX() + (i == 1 ? 5 : i == 2 ? -5 : 0), z = getBlockZ() + (i == 3 ? 5 : i == 4 ? -5 : 0);
            if (level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > getBlockY() + (i == 0 ? 1 : 4)) {
                return false;
            }
        }
        return true;
    }

    /** How high it is above solid ground, or NaN over water, over fire or over nothing. */
    double altitude() {
        var hit = level().clip(new ClipContext(position().add(0, 0.5, 0), position().subtract(0, DEEP, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, this));
        boolean none = hit.getType() == HitResult.Type.MISS || !level().getFluidState(hit.getBlockPos()).isEmpty();
        return none ? Double.NaN : Math.max(0, getY() - hit.getLocation().y);
    }

    /** One tick of its flight towards there. It climbs over what is in its way. */
    void fly(Vec3 to, double speed) {
        Vec3 way = to.subtract(position());
        double far = way.length();
        Vec3 wanted = far < 1e-3 ? Vec3.ZERO : way.scale(Math.min(speed * GalevoltConfig.speed(), far * 0.15) / far);
        Vec3 middle = position().add(0, getBbHeight() / 2, 0);
        Vec3 ahead = new Vec3(glide.x, 0, glide.z);
        if (horizontalCollision || ahead.lengthSqr() > 1e-3 && !isFree(middle, middle.add(ahead.normalize().scale(7)))) {
            wanted = new Vec3(wanted.x * 0.3, 0.35, wanted.z * 0.3);
        }
        glide = glide.lerp(wanted, 0.1);
        setDeltaMovement(glide);
        if (glide.horizontalDistance() > 0.12) {
            turnTowards(glide.x, glide.z, FLIGHT_TURN);
        }
    }

    boolean isFree(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    // Moves

    /** Starts this move at once. */
    @Override
    public void begin(GalevoltMove next) {
        set(TEMPO, temper.isEnraged());
        mind.began(next);
        reached.clear();
        caught = null;
        // Shot down, it has something else to recover from.
        spent &= next == GalevoltMove.LANDING;
        setNoGravity(isAirborne() && next != GalevoltMove.FALL);
        super.begin(next);
    }

    /** Nothing holds it up there. */
    @Override
    public void pinned() {
        if (isAirborne() && move() != GalevoltMove.FALL) {
            begin(GalevoltMove.FALL);
        }
        super.pinned();
    }

    /** What begins in the sky takes it there first, and what begins on the ground brings it down. */
    @Override
    protected void obey(GalevoltMove move) {
        double high = GalevoltHunt.HIGH * getScale(), altitude = altitude();
        if (move.isFromTheAir() && (!isAirborne() || altitude < high / 2)) {
            Vec3 top = position().add(0, getBbHeight(), 0), up = top.add(0, high, 0);
            double free = level().clip(new ClipContext(top, up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().y - top.y;
            setPos(getX(), getY() + free, getZ());
            setAirborne(true);
        } else if (!move.isFromTheAir() && isAirborne()) {
            setPos(getX(), getY() - (Double.isNaN(altitude) ? 0 : altitude), getZ());
            setAirborne(false);
            setDeltaMovement(Vec3.ZERO);
        }
        super.obey(move);
    }

    @Override
    protected void act(GalevoltMove move, int tick, @Nullable LivingEntity target) {
        // Each one is recognised without being seen.
        if (move.isBeam()) {
            // It comes while the beam is gathered: the sky needs about that long to turn dark.
            raiseStorm(move.length(is(TEMPO)) - move.move().ticks() + move.move().hitsFrom() + STORM_STAYS);
        }
        switch (move) {
            case LEFT_SWEEP, RIGHT_SWEEP -> playSound(SoundEvents.PHANTOM_SWOOP, 2, 0.5f);
            case LEFT_SLAM, RIGHT_SLAM -> playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 0.8f);
            case HORN_CHARGE -> playSound(SoundEvents.RAVAGER_ROAR, 2, 1.3f);
            case TAIL_SWEEP -> playSound(SoundEvents.SKELETON_AMBIENT, 2, 0.5f);
            case LEAP, DIVE, SWOOP -> playSound(SoundEvents.PHANTOM_DEATH, 2.5f, 0.5f);
            case PIN -> playSound(SoundEvents.WARDEN_ANGRY, 2, 1.4f);
            case DISCHARGE -> playSound(SoundEvents.BEACON_POWER_SELECT, 2, 2);
            case BEAM, AIR_BEAM -> playSound(SoundEvents.BEACON_ACTIVATE, 3, 1.6f);
            case ULTIMATE -> playSound(SoundEvents.BEACON_ACTIVATE, 5, 0.6f);
            case EXHAUSTED -> playSound(SoundEvents.BEACON_DEACTIVATE, 3, 0.7f);
            case STAGGER, CRASH, FALL -> playSound(SoundEvents.RAVAGER_STUNNED, 2, 0.8f);
            case ROAR, TAKEOFF, LANDING -> {}
        }
    }

    /** What comes next is up to {@link GalevoltHunt}. */
    @Nullable
    @Override
    protected BeastThought.Pause<BeastThought> pauseAfter(GalevoltMove move, int before) {
        return null;
    }

    /** Its own hunt decides, see {@link GalevoltMind}. */
    @Override
    protected boolean suits(GalevoltMove move, double distance, double angle, boolean turnsFirst) {
        return false;
    }

    @Override
    protected void recover() {
        super.recover();
        hunt.forget();
        temper.calm();
        charge.broken(brokenParts());
        charge.calm();
        roars = met = spent = false;
    }

    @Override
    public List<BeastCondition> conditions() {
        List<BeastCondition> all = new ArrayList<>(super.conditions());
        all.add(new BeastCondition("enraged", this::isEnraged, () -> {
            temper.force(true, getHealth() / getMaxHealth());
            roars = true;
            share();
        }));
        all.add(new BeastCondition("calm", () -> !isEnraged(), () -> {
            temper.force(false, getHealth() / getMaxHealth());
            share();
        }));
        all.add(new BeastCondition("charged", () -> is(OVERCHARGED), () -> {
            charge.calm();
            charge.hold(GalevoltCharge.MOST);
            share();
        }));
        return all;
    }

    @Override
    protected void describe(Consumer<Component> lines) {
        if (temper.isEnraged()) {
            lines.accept(condition("enraged", temper.ticksLeft()));
        }
        lines.accept(Component.translatable("baton.wyverncraft.charge", (int) charge.held(), charge.capacity(),
                Component.translatable("baton.wyverncraft.charge_" + Names.of(chargeLevel()))));
        if (isAirborne()) {
            lines.accept(Component.translatable("baton.wyverncraft.airborne"));
        }
    }

    /** Heard from about 130 blocks, quieter with the distance. */
    @Override
    protected void call() {
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 8, 1.5f);
    }

    /** Its rage makes it prepare faster, and some moves last as long as they need. */
    @Override
    protected void perform(GalevoltMove move, @Nullable LivingEntity target) {
        if (move == GalevoltMove.FALL) {
            fall();
            return;
        }
        BeastMove rules = move.move();
        float before = moment(-1), now = moment(0);
        if (now >= rules.ticks()) {
            ended(move, target);
            return;
        }
        if (target != null && now < rules.lockFrom()) {
            face(target);
        }
        play(move, before, now, target);
        // A wall may have stopped it.
        if (move() == move && rules.isHitting((int) now)) {
            strike(move, (int) now);
        }
    }

    /** Some moves call for another one at once. For the others {@link GalevoltHunt} decides, and it brings it down over solid ground once it is spent. */
    private void ended(GalevoltMove move, @Nullable LivingEntity target) {
        spent |= move == GalevoltMove.ULTIMATE;
        if (move == GalevoltMove.LANDING && spent) {
            begin(GalevoltMove.EXHAUSTED);
        } else if (move == GalevoltMove.TAKEOFF && target != null && chargeLevel() == GalevoltCharge.Level.OVERCHARGED) {
            begin(GalevoltMove.ULTIMATE);
        } else {
            rest();
            hunt.rested();
        }
    }

    private void play(GalevoltMove move, float before, float now, @Nullable LivingEntity target) {
        BeastMove rules = move.move();
        boolean locks = passes(rules.lockFrom(), before, now), strikes = passes(rules.hitsFrom(), before, now), hits = rules.isHitting((int) now);
        if (strikes) {
            charge.gain(GalevoltCharge.gainOf(move) * GalevoltConfig.chargeGain());
        }
        switch (move) {
            case ROAR -> {
                if (passes(GalevoltMove.CRIES, before, now)) {
                    roar();
                }
            }
            case LEFT_SWEEP, RIGHT_SWEEP, TAIL_SWEEP -> {
                if (strikes) {
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5f);
                    scrape(around(rules.zone().from(), 5));
                }
                if (hits) {
                    // Dust where the wing or the tail passes.
                    Vec3 at = around(rules.angle(now + 0.5), 6);
                    burst(crumbs(BlockPos.containing(at.x, getY() - 0.2, at.z)), at.add(0, 0.2, 0), 6);
                }
            }
            case LEFT_SLAM, RIGHT_SLAM -> {
                if (strikes) {
                    Vec3 at = around(rules.zone().from(), 5);
                    thud(0, 0.6f);
                    shockwave(at, 3);
                    scrape(at);
                }
            }
            case HORN_CHARGE -> rush(rules, now);
            case LEAP -> {
                if (locks) {
                    from = position();
                    aim = landing(target);
                    dust(getX(), getZ(), 40);
                    playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.8f);
                }
                if (now >= rules.lockFrom()) {
                    leap(rules, now, strikes);
                }
            }
            case PIN -> pin(rules, before, now, target);
            case DISCHARGE -> {
                if (strikes) {
                    playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 1.6f);
                }
                if (hits) {
                    double far = (3 + (now - rules.hitsFrom()) * 1.4) * getScale();
                    ring(ParticleTypes.ELECTRIC_SPARK, position().add(0, 1, 0), far, 3);
                }
            }
            case BEAM, AIR_BEAM, ULTIMATE -> {
                if (isAirborne()) {
                    hover(0);
                }
                beam(move, before, now, locks, strikes, hits, target);
            }
            case TAKEOFF -> {
                if (passes(GalevoltMove.RISES, before, now)) {
                    setAirborne(true);
                    dust(getX(), getZ(), 60);
                }
                if (isAirborne()) {
                    glide = new Vec3(glide.x * 0.9, 0.42, glide.z * 0.9);
                    setDeltaMovement(glide);
                    flap(now);
                }
            }
            case LANDING -> {
                if (isAirborne()) {
                    double altitude = altitude();
                    double down = Double.isNaN(altitude) ? 0.5 : altitude / Math.max(1, GalevoltMove.TOUCHES - now);
                    setDeltaMovement(getDeltaMovement().x * 0.9, -Math.min(1.2, down), getDeltaMovement().z * 0.9);
                    flap(now);
                }
                if (passes(GalevoltMove.TOUCHES, before, now)) {
                    setAirborne(false);
                    thud(50, 0.8f);
                }
            }
            case DIVE -> dive(rules, now, locks, strikes, target);
            case SWOOP -> swoop(rules, now, locks, strikes, target);
            case CRASH -> {
                if (passes(2, before, now)) {
                    shockwave(position(), 3);
                }
            }
            case EXHAUSTED, STAGGER, FALL -> {}
        }
    }

    /** A place on the ground around it, in degrees from its front, positive to its left. */
    private Vec3 around(double angle, double far) {
        return position().add(Vec3.directionFromRotation(0, getYRot() - (float) angle).scale(far * getScale()));
    }

    private void flap(float now) {
        if ((int) now % 9 == 0) {
            playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.8f);
        }
    }

    private void roar() {
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, isEnraged() ? 1.35f : 1.15f);
        met = true;
        roars = false;
        for (ServerPlayer player : ((ServerLevel) level()).players()) {
            if (canAttack(player) && distanceOnGround(player.position()) <= ROARS_WITHIN && Math.abs(player.getY() - getY()) < 8) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ROAR_SLOWS, 2, false, false));
                push(player, 1);
            }
        }
        ring(isEnraged() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF, position().add(0, 0.5, 0), 4 * getScale(), 2);
    }

    private void push(LivingEntity one, double strength) {
        one.knockback(strength, getX() - one.getX(), getZ() - one.getZ());
        one.hurtMarked = true;
    }

    /** Straight ahead. A wall stops it, and it hurts. */
    private void rush(BeastMove rules, float now) {
        if (rules.isHitting((int) now)) {
            if (horizontalCollision && now > rules.hitsFrom() + 2 && getDeltaMovement().horizontalDistance() < RUSH * getScale() * 0.4) {
                thud(80, 0.5f);
                begin(GalevoltMove.STAGGER);
                return;
            }
            carry(RUSH * Math.min(1.2, GalevoltConfig.speed()));
            if ((int) now % 2 == 0) {
                dust(getX(), getZ(), 8);
            }
        } else if (now > rules.hitsTo() && now < rules.hitsTo() + 8) {
            // It slides, then stops.
            carry(RUSH * Math.pow(0.7, now - rules.hitsTo()));
        }
    }

    /** Where it falls to have its target under its wings: on the ground, a little before it. */
    private Vec3 landing(@Nullable LivingEntity target) {
        Vec3 to = target == null ? around(0, 8) : target.position();
        Vec3 way = to.subtract(position()).multiply(1, 0, 1);
        double far = way.length(), goes = Mth.clamp(far - LANDS_BEFORE * getScale(), 0, 20 * getScale());
        Vec3 at = far < 1e-3 ? position() : position().add(way.scale(goes / far));
        var ground = level().clip(new ClipContext(new Vec3(at.x, to.y + 2, at.z), new Vec3(at.x, to.y - 24, at.z), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        return new Vec3(at.x, ground.getType() == HitResult.Type.MISS ? to.y : ground.getLocation().y, at.z);
    }

    /** Goes there in this tick, no faster than it could: something may be in its way. */
    private void go(Vec3 to, double most) {
        Vec3 step = to.subtract(position());
        double far = step.length();
        setDeltaMovement(far > most ? step.scale(most / far) : step);
    }

    private void leap(BeastMove rules, float now, boolean strikes) {
        float part = (now - rules.lockFrom()) / (rules.hitsFrom() - rules.lockFrom());
        if (strikes) {
            setNoGravity(false);
            setDeltaMovement(0, -0.5, 0);
            lands();
        } else if (part < 1) {
            setNoGravity(true);
            go(from.lerp(aim, part).add(0, 4 * LEAPS_HIGH * getScale() * part * (1 - part), 0), 1.8);
        }
    }

    private void lands() {
        thud(60, 0.6f);
        shockwave(position(), 4);
        scrape(position());
    }

    private void pin(BeastMove rules, float before, float now, @Nullable LivingEntity target) {
        if (now >= rules.lockFrom() && now < rules.hitsFrom()) {
            double far = target == null ? 6 : distanceOnGround(target.position());
            carry(Mth.clamp((far - HOLDS_AT) / Math.max(1, rules.hitsFrom() - now), 0, 1.1));
        }
        if (passes(rules.hitsFrom(), before, now)) {
            thud(30, 0.9f);
        }
        if (caught == null) {
            return;
        }
        // Whoever rolls away in time is free.
        if (!caught.isAlive() || caught.isRemoved() || caught.level() != level() || Combat.get(caught).stance() == Stance.ROLLING
                || distanceOnGround(caught.position()) > 9) {
            caught = null;
            return;
        }
        Vec3 spot = around(0, HOLDS_AT);
        if (caught.position().distanceToSqr(spot) > 0.3 && level().noCollision(caught, caught.getBoundingBox().move(spot.subtract(caught.position())))) {
            caught.teleportTo(spot.x, spot.y, spot.z);
        }
        caught.setDeltaMovement(Vec3.ZERO);
        caught.hurtMarked = true;
        if (passes(GalevoltMove.BITES, before, now)) {
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.6f);
            hurtCaught(GalevoltMove.PIN_BITE);
        } else if (passes(GalevoltMove.SHOCKS, before, now)) {
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 1.8f);
            burst(ParticleTypes.ELECTRIC_SPARK, caught.position().add(0, 1, 0), 30);
            hurtCaught(GalevoltMove.PIN_SHOCK);
        } else if (passes(GalevoltMove.RELEASES, before, now)) {
            push(caught, 1.6);
            caught = null;
        }
    }

    private void hurtCaught(BeastMove blow) {
        ServerPlayer player = caught;
        BeastBlows.strike(this, blow.stronger(strength(GalevoltMove.PIN)), new BlowArea.Held(player), player.getEyePosition(), new Reached(),
                damageSources().mobAttack(this).typeHolder());
    }

    /** Waits in the air, this much higher at each tick. */
    private void hover(double up) {
        glide = new Vec3(glide.x * 0.85, Mth.lerp(0.2, glide.y, up), glide.z * 0.85);
        setDeltaMovement(glide);
    }

    private void dive(BeastMove rules, float now, boolean locks, boolean strikes, @Nullable LivingEntity target) {
        if (now < rules.lockFrom()) {
            hover(0.12);
            return;
        }
        if (locks) {
            aim = landing(target);
            playSound(SoundEvents.PHANTOM_SWOOP, 3, 0.5f);
        }
        if (strikes) {
            setAirborne(false);
            setDeltaMovement(0, -0.8, 0);
            lands();
        } else if (now < rules.hitsFrom()) {
            go(position().add(aim.subtract(position()).scale(1 / Math.max(1, rules.hitsFrom() - now))), 2.5);
        }
    }

    private void swoop(BeastMove rules, float now, boolean locks, boolean strikes, @Nullable LivingEntity target) {
        if (now < rules.lockFrom() || locks) {
            aim = target == null ? around(0, 10).subtract(0, 6, 0) : target.position();
        }
        if (strikes) {
            playSound(SoundEvents.PHANTOM_SWOOP, 3, 0.6f);
        }
        double altitude = altitude(), low = HOVERS_LOW * getScale();
        if (now < rules.hitsFrom()) {
            double down = Math.min(getY() - aim.y - low, Double.isNaN(altitude) ? 20 : altitude - low) / Math.max(1, rules.hitsFrom() - now);
            Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(SWOOPS * 0.3);
            glide = glide.lerp(new Vec3(ahead.x, 0, ahead.z), 0.2).with(Direction.Axis.Y, -Mth.clamp(down, -0.5, 1.2));
        } else if (now <= rules.hitsTo()) {
            // It follows the ground, and jumps over what stands in its way.
            double up = horizontalCollision ? 0.5 : altitude < low ? 0.25 : altitude > low + 1 ? -0.2 : 0;
            Vec3 way = Vec3.directionFromRotation(0, getYRot());
            // Well past its target it slows down: it has to come back.
            double past = position().subtract(aim).dot(way) / getScale();
            glide = way.scale(SWOOPS * getScale() * GalevoltConfig.speed() * Mth.clamp((14 - past) / 7, 0.3, 1)).add(0, up, 0);
            if ((int) now % 3 == 0 && altitude < 2) {
                dust(getX(), getZ(), 8);
            }
        } else {
            glide = new Vec3(glide.x * 0.93, 0.4, glide.z * 0.93);
            flap(now);
        }
        setDeltaMovement(glide);
    }

    /** As long as it takes. */
    private void fall() {
        Vec3 way = getDeltaMovement();
        setDeltaMovement(way.x * 0.95, Math.min(way.y, -0.1), way.z * 0.95);
        if (stateTicks() > 1 && (onGround() || isInWater()) || stateTicks() > 200) {
            setAirborne(false);
            thud(100, 0.5f);
            begin(GalevoltMove.CRASH);
        }
    }

    private void raiseStorm(int ticks) {
        if (GalevoltConfig.raisesStorm()) {
            BeastStorm.raise((ServerLevel) level(), ticks);
        }
    }

    /** Lightning that falls there and hurts nobody. */
    private void bolt(Vec3 at) {
        if (!level().canSeeSky(BlockPos.containing(at))) {
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 0.8f);
            return;
        }
        var bolt = EntityType.LIGHTNING_BOLT.create(level());
        if (bolt != null) {
            bolt.moveTo(at);
            bolt.setVisualOnly(true);
            level().addFreshEntity(bolt);
        }
    }

    /** Lightning falls on its back and crackles, louder and higher until the beam leaves. */
    private void gather(GalevoltMove move, float before, float now) {
        int lasts = move.move().lockFrom();
        for (float share : move == GalevoltMove.ULTIMATE ? ULTIMATE_BOLTS : BOLTS) {
            if (passes(Math.round(share * lasts), before, now)) {
                Vec3 at = position().add(0, getBbHeight() * 0.8, 0);
                bolt(at);
                burst(ParticleTypes.ELECTRIC_SPARK, at, 40);
            }
        }
        for (int crackle = CRACKLES; crackle <= lasts; crackle += CRACKLES) {
            if (passes(crackle, before, now)) {
                float gathered = move.gathers(now);
                playSound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1 + 2 * gathered, 0.6f + gathered);
                playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4f + gathered, 1.2f + 0.7f * gathered);
            }
        }
    }

    private void beam(GalevoltMove move, float before, float now, boolean locks, boolean strikes, boolean hits, @Nullable LivingEntity target) {
        boolean ultimate = move == GalevoltMove.ULTIMATE;
        gather(move, before, now);
        if (locks) {
            beam = towards(target);
            playSound(SoundEvents.BEACON_POWER_SELECT, ultimate ? 5 : 3, ultimate ? 1 : 1.8f);
        }
        if (strikes && ultimate) {
            charge.discharge();
        }
        if (now >= move.move().lockFrom()) {
            // Clients know where it goes before it leaves: they may be a little ahead.
            double range = (ultimate ? GalevoltMove.ULTIMATE_RANGE : move == GalevoltMove.BEAM ? GalevoltMove.BEAM_RANGE : GalevoltMove.AIR_BEAM_RANGE)
                    * getScale();
            Vec3 start = beamStart();
            Vec3 end = level().clip(new ClipContext(start, start.add(beam.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
            entityData.set(BEAM_END, end.toVector3f());
        }
        if (strikes) {
            raiseStorm(move.move().hitsTo() - move.move().hitsFrom() + STORM_STAYS);
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 4, ultimate ? 0.5f : 0.7f);
            Vec3 end = beamEnds();
            bolt(end);
            burst(ParticleTypes.ELECTRIC_SPARK, end, ultimate ? 80 : 40);
            burst(ultimate ? ParticleTypes.EXPLOSION : ParticleTypes.POOF, end, 6);
        }
        // It rumbles and cracks for as long as it lasts.
        int since = (int) now - move.move().hitsFrom();
        if (hits && since % 20 == 0) {
            playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, ultimate ? 8 : 5, (ultimate ? 0.7f : 0.95f) + 0.15f * random.nextFloat());
        }
        if (hits && since % 5 == 0) {
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 2.5f, (ultimate ? 0.6f : 0.9f) + 0.4f * random.nextFloat());
            burst(ParticleTypes.ELECTRIC_SPARK, beamEnds(), ultimate ? 25 : 12);
        }
    }

    /** From the muzzle to the chest of its target, or straight ahead. No further aside than its neck can. */
    private Vec3 towards(@Nullable LivingEntity target) {
        if (target == null) {
            return Vec3.directionFromRotation(isAirborne() ? 40 : 5, getYRot());
        }
        Vec3 way = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(beamStart());
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        return Vec3.directionFromRotation(pitch, getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -BEAM_ASIDE, BEAM_ASIDE));
    }

    private double strength(GalevoltMove move) {
        return GalevoltConfig.damage() * GalevoltMind.strength(move, chargeLevel(), is(TEMPO), charge.capacity());
    }

    private void strike(GalevoltMove move, int tick) {
        BeastMove rules = move.move().scaled(getScale()).stronger(strength(move));
        var type = (rules.heavy() ? damageSources().source(BeastBlows.CRUSHING) : damageSources().mobAttack(this)).typeHolder();
        List<LivingEntity> hurt;
        if (move.isBeam()) {
            Vec3 start = beamStart(), end = beamEnds();
            double wide = (move == GalevoltMove.ULTIMATE ? ULTIMATE_RADIUS : BEAM_RADIUS) * getScale();
            // It also bursts where it ends.
            BlowArea area = new BlowArea.Ray(start, end, wide).or(new BlowArea.Ray(end, end, wide + BURSTS_WITHIN));
            hurt = BeastBlows.strike(this, rules, area, start, reached, type);
        } else {
            hurt = BeastBlows.strike(this, rules, new BlowArea.Slice(this, rules, tick, move == GalevoltMove.SWOOP ? 3 : 0),
                    position().add(0, species().shoulder() * getScale(), 0), reached, type);
        }
        for (LivingEntity one : hurt) {
            switch (move) {
                case PIN -> caught = caught == null && one instanceof ServerPlayer player ? player : caught;
                case DISCHARGE -> {
                    one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHOCK_SLOWS, 1, false, false));
                    push(one, 0.8);
                }
                case HORN_CHARGE -> push(one, 1.6);
                default -> {
                    if (!rules.heavy()) {
                        push(one, 1.1);
                    }
                }
            }
        }
    }

    // What is seen

    /** What the ground is made of jumps in a circle. */
    private void shockwave(Vec3 at, double wide) {
        ring(crumbs(BlockPos.containing(at.x, at.y - 0.2, at.z)), at.add(0, 0.2, 0), wide * getScale(), 5);
    }

    private void ring(ParticleOptions what, Vec3 middle, double wide, int each) {
        for (int i = 0; i < 16; i++) {
            Vec3 at = middle.add(Vec3.directionFromRotation(0, i * 22.5f).scale(wide));
            ((ServerLevel) level()).sendParticles(what, at.x, at.y, at.z, each, 0.4, 0.2, 0.4, 0.15);
        }
    }

    // Damage

    /** Exhausted, it no longer protects its head nor its body. */
    @Override
    public boolean hurt(CreaturePart<?> part, DamageSource source, float amount) {
        boolean exposed = move() == GalevoltMove.EXHAUSTED && (part.name().equals(GalevoltBody.HEAD.name()) || part.name().equals(GalevoltBody.BODY.name()));
        return super.hurt(part, source, exposed ? amount * EXPOSED : amount);
    }

    /** Hurt enough in the sky, it falls. */
    @Override
    public void onDamageTaken(DamageContainer hit) {
        super.onDamageTaken(hit);
        if (isAirborne() && hit.getNewDamage() > 0 && !isDeadOrDying() && move() != GalevoltMove.FALL) {
            wounds += hit.getNewDamage();
            if (wounds >= getMaxHealth() * SHOT_DOWN) {
                begin(GalevoltMove.FALL);
            }
        }
    }

    @Override
    protected void onBroken(BeastPart part, Vec3 at) {
        charge.broken(brokenParts());
        charge.lose(GalevoltCharge.PART_LOSES);
        burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.YELLOW_TERRACOTTA.defaultBlockState()), at, 60);
        burst(ParticleTypes.ELECTRIC_SPARK, at, 25);
        playSound(SoundEvents.SHIELD_BREAK, 2, 0.6f);
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.5f);
    }

    /** Its horns and its wings do not break like those of the others. */
    @Override
    protected Component news(BeastPart part) {
        return part == GalevoltBody.TAIL ? super.news(part) : Component.translatable("message.wyverncraft.galevolt_broken_" + part.kind());
    }

    @Override
    protected Daze<GalevoltMove> daze() {
        return new Daze<>(GalevoltMove.CRASH, 42, 66);
    }

    /** From the sky, it has to come down first. */
    @Override
    protected void fallDazed(GalevoltMove move) {
        if (!isAirborne()) {
            super.fallDazed(move);
        } else if (move() != GalevoltMove.FALL) {
            begin(GalevoltMove.FALL);
        }
    }

    /** Whatever it was doing stops, its beam as well. In the sky it falls, and already down it stays there. */
    @Nullable
    @Override
    protected GalevoltMove whenBroken(BeastPart part) {
        GalevoltMove move = move();
        return isAirborne() ? move == GalevoltMove.FALL ? null : GalevoltMove.FALL
                : move == GalevoltMove.CRASH || move == GalevoltMove.EXHAUSTED ? null : GalevoltMove.STAGGER;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Killed in the sky, its body falls. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && !level().isClientSide) {
            caught = null;
            charge.calm();
            setAirborne(false);
            share();
        }
    }

    @Override
    protected void dying(int tick) {
        if (tick == GalevoltPoses.POSES.deathTicks() / 2) {
            thud(80, 0.6f);
        }
    }

    // Body

    @Override
    public int getMaxHeadYRot() {
        return 60;
    }

    /** Its moves follow its rhythm, it flies as it moves, and it goes softly from one pose to the next. */
    @Override
    public void pose(float partialTick, float headYaw, float headPitch, float[] out) {
        GalevoltMove move = move();
        if (isDeadOrDying()) {
            super.pose(partialTick, headYaw, headPitch, out);
        } else {
            if (move != null) {
                GalevoltPoses.POSES.move(move, moment(partialTick), out);
            } else {
                super.pose(partialTick, headYaw, headPitch, out);
                float amount = seen(AMOUNT, partialTick);
                if (amount > 0) {
                    GalevoltPoses.fly(KeyFrames.smooth(amount), seen(BEATS, partialTick), seen(EFFORT, partialTick), seen(SPEED, partialTick),
                            seen(BANK, partialTick), out);
                }
            }
            GalevoltPoses.charge(KeyFrames.smooth(seen(ORGANS, partialTick)), out);
        }
        easing.apply(partialTick, out);
    }

    private float seen(int what, float partialTick) {
        return Mth.lerp(partialTick, looked[what], looks[what]);
    }

    @Override
    public float turned(float partialTick) {
        GalevoltMove move = move();
        return move == null || isDeadOrDying() ? 0 : (float) move.turn(moment(partialTick));
    }

    // Voice

    @Override
    protected SoundEvent getAmbientSound() {
        return isAggressive() ? SoundEvents.RAVAGER_AMBIENT : SoundEvents.PHANTOM_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(SoundEvents.RAVAGER_STEP, 1, 0.6f);
    }

    @Override
    public float getVoicePitch() {
        return 0.6f + random.nextFloat() * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return 2;
    }
}
