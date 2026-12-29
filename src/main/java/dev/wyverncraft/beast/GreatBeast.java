package dev.wyverncraft.beast;

import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.baton.BeastWatch;
import dev.wyverncraft.beast.carving.Carcass;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.Carvings;
import dev.wyverncraft.beast.carving.Rewards;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.Quarry;
import dev.wyverncraft.hunt.rules.Engagement;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.ai.goal.Goal;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A beast that is hunted: made of parts that are aimed at and that break, with attacks that are announced, a territory, and a body to carve.
 * Its {@link BeastSpecies} says what it is made of. What is left to a class like {@link Corvalith} is which attack suits a moment, what one does besides
 * hurting, and its sounds.
 *
 * <p>Every one has its own size, in the scale attribute of the game: 1 is the ordinary one.
 *
 * <p>What breaks gives the loot table {@code beast/<species>_<kind of part>} to each hunter, with the text
 * {@code message.<namespace>.broken_<kind of part>}. The body is carved with {@code beast/<species>_body}.
 */
@AddonApi
public abstract class GreatBeast<M extends BeastAction, T extends BeastThought> extends Monster implements CreaturePart.Owner, Woundable, Carcass, Quarry {
    /** How long a body takes to fade away, in ticks. */
    public static final int FADE_TICKS = 40;

    /** After an attack without any thought, when it limps. */
    private static final int REST_LIMPING = 20;
    /** Hunters further than this when a part breaks get nothing from it. */
    private static final double SHARES_WITHIN = 64;
    private static final int CORPSE_SYNC_TICKS = 20;
    /** Share of its health that the baton leaves it. */
    private static final float DYING = 0.0999f;
    /** Between two times the same order. */
    private static final int REPEATS_AFTER = 20;
    /** An open wound bleeds this often. */
    private static final int BLEEDS_EVERY = 6;

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.INT);
    /** The thought and its length, see {@link #think}. */
    private static final EntityDataAccessor<Integer> THOUGHT = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BROKEN = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOUNDED = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CORPSE = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DAZED = SynchedEntityData.defineId(GreatBeast.class, EntityDataSerializers.BOOLEAN);
    private static final int THOUGHT_LENGTH_SHIFT = 8;

    /** Then one for each severed part: {@code SeveredTail}. */
    private static final String HEIGHT_TAG = "Height", PARTS_TAG = "PartDamage", WOUNDS_TAG = "Wounds", FLED_TAG = "Fled", CORPSE_TAG = "CorpseTicks", SEVERED_TAG = "Severed";

    private final BeastSpecies<M, T> species;
    private final MultipartBody body;
    private final BeastSkeleton skeleton;
    private final float[] pose;

    /** Since the move or the thought began, or since the last one ended. */
    private int stateTicks;
    /** Since its death. */
    private int corpseTicks;
    private final Carvings carvings;

    // Client only: how much it steps on the spot, for its turns
    private float stepping, steppingBefore, steps;

    // Server only
    private final BeastHunt<M, T> hunt = new BeastHunt<>(this);
    private final BeastTerritory territory = new BeastTerritory(this);
    private final BeastBreaks breaks;
    private final BeastWounds wounds;
    private float healthBefore;
    @Nullable
    private M last;
    /** Ticks left on the ground. Not saved. */
    private int dazedTicks;
    private int thoughtBefore = BeastThought.CHAIN_TICKS, restTicks;
    private boolean fled;
    private final Reached reached = new Reached();
    private final Map<BeastPart, UUID> severed = new HashMap<>();
    /** Under the orders of somebody, see {@link #direct}. Not saved. */
    private boolean held, repeats;
    @Nullable
    private M ordered;

    protected GreatBeast(EntityType<? extends GreatBeast<M, T>> type, Level level, BeastSpecies<M, T> species) {
        super(type, level);
        this.species = species;
        body = new MultipartBody(species.parts().stream().flatMap(part -> part.boxes().stream()
                .map(box -> new CreaturePart<>(this, part.name(), part.kind(), box.width(), box.height()))).toArray(CreaturePart<?>[]::new));
        skeleton = new BeastSkeleton(species);
        pose = new float[species.poses().size()];
        carvings = new Carvings(species.carvings());
        breaks = new BeastBreaks(species.parts());
        wounds = new BeastWounds(species.parts());
        moveControl = new BeastSteering(this);
        lookControl = new LookControl(this) {
            /** The game only does it on the way. Here the body does not follow the head. */
            @Override
            protected void clampHeadRotationToBody() {
                yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, getMaxHeadYRot());
            }
        };
        setId(ENTITY_COUNTER.getAndAdd(body.size() + 1) + 1);
        goalSelector.addGoal(1, hunt);
        goalSelector.addGoal(2, new BeastReturn(this));
    }

    /** For a species that does something else than coming closer and attacking. Called once, by its constructor. It never flees by itself then. */
    protected final void huntWith(Goal own) {
        goalSelector.removeGoal(hunt);
        goalSelector.addGoal(1, own);
    }

    /** Those of a great beast: it stands firm, climbs a block and sees far. */
    public static AttributeSupplier.Builder attributes(double health, double speed) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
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

    public final BeastSpecies<M, T> species() {
        return species;
    }

    // What a species decides. Server side.

    /**
     * Whether this move makes sense against a target there. One of those that do is chosen, not the last one again if there is a choice.
     *
     * @param distance   on the ground, in blocks of an ordinary one
     * @param angle      direction of the target in degrees, 0 in front
     * @param turnsFirst it would rather turn towards somebody behind it than strike there at once
     */
    protected abstract boolean suits(M move, double distance, double angle, boolean turnsFirst);

    /**
     * What it does after a move, or null to go straight on with the next one.
     *
     * @param before ticks of the pause before that move, 0 when there was none
     */
    @Nullable
    protected abstract BeastThought.Pause<T> pauseAfter(M move, int before);

    /** Everything that a move does at this tick besides hurting: sounds, dust, a leap. 0 is the moment it begins. */
    protected void act(M move, int tick, @Nullable LivingEntity target) {}

    /** The move that a broken part throws it in, at once, or null to go on with what it does. */
    @Nullable
    protected M whenBroken(BeastPart part) {
        return null;
    }

    /**
     * A move or a thought has just begun or ended, on both sides.
     *
     * @param held the pose it leaves, for a species that goes softly from one to the next
     */
    protected void leaves(float[] held) {}

    /**
     * What it does while it is stunned, or null to stand still.
     *
     * @param move of its fall
     * @param from the tick it goes back to, as long as the stun lasts, whenever it comes to {@code to}. It should look the same at both.
     */
    protected record Daze<M>(M move, int from, int to) {}

    @Nullable
    protected Daze<M> daze() {
        return null;
    }

    /** What is seen and heard of it. {@code at}: where the part is. */
    protected void onBroken(BeastPart part, Vec3 at) {}

    /** Slower, and it stops more often. */
    public boolean isLimping() {
        return false;
    }

    /** It has just begun to run away. */
    protected void flees() {}

    /** It appeared by itself and nobody hunts it: what lets it be found from far away. A sound of volume 8 is heard from 130 blocks. */
    protected void call() {}

    /** Each tick of its last fall and of its body. */
    protected void dying(int tick) {}

    // Size

    @Override
    public float getHeight() {
        return species.size().ordinary() * getScale();
    }

    /** Server side. The attribute is saved and sent by the game, and carries the drawing, the shadow and the box around the body. */
    public void setHeight(float height) {
        getAttribute(Attributes.SCALE).setBaseValue(species.size().scale(height));
        refreshDimensions();
        placeParts();
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group) {
        setHeight(species.size().random(random::nextDouble));
        territory.appear(reason == MobSpawnType.NATURAL);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    // State

    /** The current move, or null between two of them. */
    @Nullable
    public M move() {
        return at(species.moves(), entityData.get(MOVE));
    }

    /** What it does between two moves, or null when it hunts, wanders or attacks. */
    @Nullable
    public T thought() {
        return at(species.thoughts(), entityData.get(THOUGHT) & (1 << THOUGHT_LENGTH_SHIFT) - 1);
    }

    /** Clients get places from 1, and 0 for none. */
    @Nullable
    private static <E> E at(List<E> all, int place) {
        return place > 0 && place <= all.size() ? all.get(place - 1) : null;
    }

    private int thoughtLength() {
        return entityData.get(THOUGHT) >> THOUGHT_LENGTH_SHIFT;
    }

    /** Ticks since the current move began, 0 without one. */
    public float moveTicks(float partialTick) {
        return move() == null ? 0 : stateTicks + partialTick;
    }

    private void restart() {
        stateTicks = 0;
        leaves(pose);
    }

    /** Since the move or the thought began. */
    protected final int stateTicks() {
        return stateTicks;
    }

    int restTicks() {
        return restTicks;
    }

    public boolean isBroken(BeastPart part) {
        return breaks.isBroken(entityData.get(BROKEN), part);
    }

    /** Whether a wound is open there, on both sides: every hunter sees the same ones. */
    public boolean isWounded(BeastPart part) {
        int place = species.parts().indexOf(part);
        return place >= 0 && (entityData.get(WOUNDED) >> place & 1) != 0;
    }

    /** Whether any wound is open, on both sides. */
    public boolean isWounded() {
        return entityData.get(WOUNDED) != 0;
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

    /** Its hunters are gone. */
    protected void recover() {
        wounds.mend();
        entityData.set(WOUNDED, 0);
        setHealth(getMaxHealth());
        fled = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0).define(THOUGHT, 0).define(BROKEN, 0).define(WOUNDED, 0).define(CORPSE, 0).define(DAZED, false);
    }

    /** Clients count the ticks from the moment they learn about the move. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide) {
            if (MOVE.equals(key) || THOUGHT.equals(key)) {
                restart();
            } else if (CORPSE.equals(key)) {
                corpseTicks = entityData.get(CORPSE);
            }
        }
    }

    /** {@code SeveredTail} for the part {@code tail}. */
    private static String severedTag(BeastPart part) {
        return SEVERED_TAG + Character.toUpperCase(part.name().charAt(0)) + part.name().substring(1);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat(HEIGHT_TAG, getHeight());
        tag.put(PARTS_TAG, breaks.save());
        tag.put(WOUNDS_TAG, wounds.save());
        tag.putBoolean(FLED_TAG, fled);
        tag.putInt(CORPSE_TAG, corpseTicks);
        carvings.save(tag);
        territory.save(tag);
        severed.forEach((part, fallen) -> tag.putUUID(severedTag(part), fallen));
    }

    /** One without a height, from an older version or from a command, gets a random one. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (Float.isNaN(getHealth())) {
            // Killed by an older version that did not bound the damage, see hurt.
            setHealth(0);
        }
        setHeight(tag.contains(HEIGHT_TAG, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(HEIGHT_TAG) : species.size().random(random::nextDouble));
        breaks.load(tag.getCompound(PARTS_TAG));
        entityData.set(BROKEN, breaks.mask());
        wounds.load(tag.getCompound(WOUNDS_TAG));
        entityData.set(WOUNDED, wounds.mask());
        fled = tag.getBoolean(FLED_TAG);
        corpseTicks = tag.getInt(CORPSE_TAG);
        entityData.set(CORPSE, corpseTicks);
        carvings.load(tag);
        territory.load(tag);
        severed.clear();
        for (BeastPart part : species.parts()) {
            if (tag.hasUUID(severedTag(part))) {
                severed.put(part, tag.getUUID(severedTag(part)));
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (move() != null || thought() != null) {
                stateTicks++;
                goRound();
            }
            steppingBefore = stepping;
            float turning = isAlive() ? Math.min(1, Math.abs(Mth.wrapDegrees(yBodyRot - yBodyRotO)) / species.turn(false)) : 0;
            stepping = Mth.approach(stepping, turning, 0.2f);
            steps += stepping;
        } else {
            BeastWatch.report(this);
        }
        placeParts();
    }

    /** It falls, and stays there this long before it gets up. One that is already there only stays longer. Server side. */
    public final void stun(int ticks) {
        boolean lies = dazedTicks > 0;
        dazedTicks = ticks;
        if (lies) {
            return;
        }
        entityData.set(DAZED, true);
        hunt.stopFleeing();
        if (daze() != null) {
            fallDazed(daze().move());
        }
    }

    /** Something holds it: it strikes nobody. What it does without hurting, such as falling, still goes to its end. Server side, at each tick. */
    public void pinned() {
        if (move() != null && dazedTicks == 0 && onGround() && move().move().damage() > 0) {
            rest();
        }
    }

    /** For a species that has further to fall. */
    protected void fallDazed(M move) {
        begin(move);
    }

    private void goRound() {
        Daze<M> daze = entityData.get(DAZED) ? daze() : null;
        if (daze != null && move() == daze.move && stateTicks >= daze.to) {
            stateTicks = daze.from;
        }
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
    public void begin(M next) {
        entityData.set(THOUGHT, 0);
        // Sent even when it is the same one again.
        entityData.set(MOVE, species.moves().indexOf(next) + 1, true);
        restart();
        reached.clear();
        getNavigation().stop();
        act(next, 0, getTarget());
    }

    // Orders, to look at its moves

    /**
     * Makes it do a move at once, whatever it was doing. Server side.
     *
     * @param held    between two orders it stays where it is
     * @param repeats it does the last one it was given again and again
     * @param move    its place among those of its species, or anything else for none
     */
    public final void direct(boolean held, boolean repeats, int move) {
        this.held = held;
        this.repeats = repeats;
        if (isDirected()) {
            getNavigation().stop();
        }
        updateControlFlags();
        if (move >= 0 && move < species.moves().size()) {
            setNoAi(false);
            ordered = species.moves().get(move);
            obey(ordered);
        }
    }

    /** Starts a move out of its place in a fight: first puts the beast where it can do it. */
    protected void obey(M move) {
        begin(move);
    }

    public final boolean isHeld() {
        return held;
    }

    public final boolean repeats() {
        return repeats;
    }

    /** It decides nothing by itself. */
    protected final boolean isDirected() {
        return held || repeats;
    }

    @Override
    protected void updateControlFlags() {
        super.updateControlFlags();
        if (isDirected()) {
            for (var flag : List.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP)) {
                goalSelector.setControlFlag(flag, false);
            }
        }
    }

    // With the baton: what breaks it, its state and what is written above it

    /** Breaks or cuts this part at once, as a blow would. Server side. */
    public final void breakNow(BeastPart part) {
        if (part.canBreak() && breaks.hurt(part, part.strength())) {
            breakPart(part);
        }
    }

    /** Opens a wound there at once, or closes the one there is. Server side. */
    public final void switchWound(BeastPart part) {
        if (wounds.isOpen(part)) {
            wounds.close(part);
            entityData.set(WOUNDED, wounds.mask());
        } else if (isAlive() && !isCutOff(part)) {
            wounds.open(part, woundLimits().ticks());
            woundOpened(part);
        }
    }

    /** What the baton can put it in. Add those of a species to these. */
    public List<BeastCondition> conditions() {
        return List.of(new BeastCondition("whole", () -> getHealth() == getMaxHealth() && entityData.get(BROKEN) == 0, this::mend),
                new BeastCondition("dying", () -> getHealth() <= getMaxHealth() * DYING, () -> setHealth(getMaxHealth() * DYING)));
    }

    /** As if nobody had ever fought it. What was cut goes back in its place. */
    private void mend() {
        for (BeastPart part : severed.keySet()) {
            SeveredPart fallen = fallen(part);
            if (fallen != null) {
                fallen.discard();
            }
        }
        severed.clear();
        breaks.mend();
        entityData.set(BROKEN, 0);
        recover();
    }

    /** Its health, what it does and its parts, for those who look at how it works. Server side. */
    public final List<Component> report() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("baton.wyverncraft.health", Mth.ceil(getHealth()), Mth.ceil(getMaxHealth()),
                Mth.ceil(100 * getHealth() / getMaxHealth())).withStyle(ChatFormatting.RED));
        describe(line -> lines.add(line.copy().withStyle(ChatFormatting.GOLD)));
        M move = move();
        lines.add(move == null ? Component.translatable("baton.wyverncraft.nothing")
                : Component.translatable("baton.wyverncraft.now", name(move), stateTicks, move.move().ticks()));
        lines.add(getTarget() == null ? Component.translatable("baton.wyverncraft.no_target")
                : Component.translatable("baton.wyverncraft.target", getTarget().getDisplayName()));
        Ailments.report(this).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.AQUA)));
        for (BeastPart part : species.parts()) {
            if (wounds.isOpen(part) || wounds.damage(part) > 0) {
                var limits = woundLimits();
                boolean open = wounds.isOpen(part);
                lines.add(Component.translatable("baton.wyverncraft." + (open ? "wound_open" : "wound"), title(part), (int) wounds.damage(part),
                        (int) (open ? limits.holds() : wounds.threshold(part, limits))).withStyle(open ? ChatFormatting.RED : ChatFormatting.GOLD));
            }
            if (part.canBreak()) {
                lines.add(breaks.isBroken(part) ? Component.translatable("baton.wyverncraft.part_broken", title(part)).withStyle(ChatFormatting.YELLOW)
                        : Component.translatable("baton.wyverncraft.part", title(part), (int) breaks.damage(part), (int) part.strength())
                                .withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }

    /** What only this species has, in {@link #report}. */
    protected void describe(Consumer<Component> lines) {}

    /** The line of a state that ends by itself. */
    protected final Component condition(String name, int ticksLeft) {
        return Component.translatable("baton.wyverncraft.lasts", title(name), Mth.positiveCeilDiv(ticksLeft, SharedConstants.TICKS_PER_SECOND));
    }

    public final Component title(BeastPart part) {
        return Names.part(getType(), part.name());
    }

    /** Of one of its {@link #conditions}. */
    public final Component title(String condition) {
        return Component.translatableWithFallback("beast_condition." + EntityType.getKey(getType()).getNamespace() + "." + condition, condition.replace('_', ' '));
    }

    /** Those of an addon that gives them no name are shown as they are written in its code. */
    public final Component name(BeastAction move) {
        String name = move.toString().toLowerCase(Locale.ROOT);
        return Component.translatableWithFallback(EntityType.getKey(getType()).toLanguageKey("beast_move") + "." + name, name.replace('_', ' '));
    }

    /** Takes a pause of this many ticks, or ends the current one with null. Server side. */
    public void think(@Nullable T thought, int ticks) {
        entityData.set(THOUGHT, thought == null ? 0 : species.thoughts().indexOf(thought) + 1 | ticks << THOUGHT_LENGTH_SHIFT);
        restart();
        restTicks = 0;
    }

    /** The next move, or null when it has to turn or to come closer first. */
    @Nullable
    M choose(double distance, double angle, boolean turnsFirst) {
        return BeastAction.choose(species.moves().stream().filter(move -> suits(move, distance, angle, turnsFirst)).toList(), last, random.nextDouble());
    }

    /** Ends the current move. */
    protected final void rest() {
        last = move();
        entityData.set(MOVE, 0);
        BeastThought.Pause<T> pause = last == null || getTarget() == null ? null : pauseAfter(last, thoughtBefore);
        think(pause == null ? null : pause.thought(), pause == null ? 0 : pause.ticks());
        thoughtBefore = pause == null ? 0 : pause.ticks();
        restTicks = pause != null ? 0 : isLimping() ? REST_LIMPING : BeastThought.CHAIN_TICKS;
    }

    /** After the goals of the tick. A move always goes to its end, even when there is nobody left to aim at. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (dazedTicks > 0) {
            if (--dazedTicks == 0) {
                entityData.set(DAZED, false);
            } else if (daze() != null && move() == null) {
                begin(daze().move());
            }
        }
        goRound();
        tickWounds();
        territory.live();
        if (isRemoved()) {
            return;
        }
        if (territory.isCalling()) {
            call();
        }
        LivingEntity target = getTarget();
        if (target instanceof ServerPlayer hunter) {
            Recovery.engage(hunter);
        }
        if (thought() != null && stateTicks >= thoughtLength()) {
            think(null, 0);
        }
        M move = move();
        if (move != null) {
            perform(move, target);
        } else if (repeats && ordered != null && stateTicks >= REPEATS_AFTER) {
            obey(ordered);
        }
    }

    /** One tick of a move, up to its {@link #rest}. Only for a species whose moves do not always last as long, or that strike several times. */
    protected void perform(M move, @Nullable LivingEntity target) {
        BeastMove rules = move.move();
        if (stateTicks >= rules.ticks()) {
            rest();
            return;
        }
        if (stateTicks < rules.lockFrom() && target != null) {
            face(target);
        }
        act(move, stateTicks, target);
        if (rules.isHitting(stateTicks)) {
            BeastBlows.strike(this, rules.scaled(getScale()), stateTicks, species.shoulder() * getScale(), reached,
                    (rules.heavy() ? damageSources().source(BeastBlows.CRUSHING) : damageSources().mobAttack(this)).typeHolder());
        }
    }

    /** Turns its whole body towards somebody, no faster than it can. */
    protected final void face(Entity target) {
        turnTowards(target.getX() - getX(), target.getZ() - getZ(), turnPerTick());
    }

    /** Turns its whole body this way, by {@code most} degrees at once. */
    protected final void turnTowards(double x, double z, float most) {
        if (x * x + z * z > 1e-4) {
            setYRot(Mth.approachDegrees(getYRot(), direction(x, z), most));
            yBodyRot = getYRot();
        }
    }

    /** One tick straight ahead, at this many blocks a tick for an ordinary one. Gravity stays the game's own. */
    protected final void carry(double step) {
        Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(step * getScale());
        setDeltaMovement(way.x, getDeltaMovement().y, way.z);
    }

    /** Whether a move that went from one moment to the next has just come to this tick. */
    protected static boolean passes(double tick, float before, float now) {
        return before < tick && now >= tick;
    }

    /** In blocks of an ordinary one. */
    protected final double distanceOnGround(Vec3 at) {
        return at.subtract(position()).horizontalDistance() / getScale();
    }

    protected float turnPerTick() {
        return species.turn(isFleeing());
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

    /** Crumbs of the ground it stands on, that jump up there. Server side. */
    protected final void dust(double x, double z, int count) {
        burst(crumbs(BlockPos.containing(getX(), getY() - 0.2, getZ())), x, z, count);
    }

    /** Those of this block, of earth when there is none. */
    protected final ParticleOptions crumbs(BlockPos of) {
        BlockState block = level().getBlockState(of);
        return new BlockParticleOption(ParticleTypes.BLOCK, block.isAir() ? Blocks.DIRT.defaultBlockState() : block);
    }

    /** Something very heavy falls on the ground. Server side. */
    protected final void thud(int count, float pitch) {
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, pitch);
        dust(getX(), getZ(), count);
    }

    /** Particles around a place of its body. Server side. */
    protected final void burst(ParticleOptions what, Vec3 at, int count) {
        double wide = 0.6 * getScale();
        ((ServerLevel) level()).sendParticles(what, at.x, at.y, at.z, count, wide, 0.2, wide, 0.15);
    }

    /** The same with something else. */
    protected final void burst(ParticleOptions what, double x, double z, int count) {
        double wide = 0.45 * getScale();
        ((ServerLevel) level()).sendParticles(what, x, getY() + 0.3, z, count, wide, 0.4, wide, 0.2);
    }

    // Damage

    @Override
    public boolean hurt(CreaturePart<?> part, DamageSource source, float amount) {
        return body.hurt(part, source, amount, this::hurt);
    }

    /** What a species adds to the greatest damage there is must not make it infinite: the health left would be no number, and the beast neither alive nor dead. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, Math.min(amount, Float.MAX_VALUE));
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
            territory.struckBy(hunter.getUUID());
        }
        territory.stay();
        Hunts.onStruck(this, hit.getSource(), Math.min(hit.getNewDamage(), healthBefore));
        BeastPart struck = body.struck() == null ? null : species.part(body.struck().name());
        // What comes off has to be cut: a blunt blow does not count.
        boolean dull = struck != null && struck.severed() != null && hit.getSource() instanceof Strike strike && strike.blunt;
        if (struck != null && !isDeadOrDying() && !dull && breaks.hurt(struck, hit.getNewDamage() * breaking(hit.getSource()))) {
            breakPart(struck);
        }
        if (struck != null && !isDeadOrDying() && !isCutOff(struck) && hit.getSource().getEntity() instanceof ServerPlayer) {
            switch (wounds.hurt(struck, hit.getNewDamage(), woundLimits())) {
                case OPENED -> woundOpened(struck);
                case CLOSED -> woundClosed(struck);
                case NONE -> {}
            }
        }
    }

    // Wounds

    private boolean isCutOff(BeastPart part) {
        return part.severed() != null && isBroken(part);
    }

    private BeastWounds.Limits woundLimits() {
        return WoundConfig.limits(getMaxHealth());
    }

    private void woundOpened(BeastPart part) {
        entityData.set(WOUNDED, wounds.mask());
        playSound(SoundEvents.TURTLE_EGG_CRACK, 2, 0.5f);
        playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.5f, 0.6f);
        tellHunters(Component.translatable("message.wyverncraft.wound_opened", title(part), Component.keybind("key.wyverncraft.focus"))
                .withStyle(ChatFormatting.RED));
        boxesOf(part).forEach(box -> Woundable.bleed((ServerLevel) level(), box.getBoundingBox(), 25));
    }

    /** Too many ordinary blows: nobody can burst it any more. */
    private void woundClosed(BeastPart part) {
        entityData.set(WOUNDED, wounds.mask());
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 1.5f, 0.6f);
        tellHunters(Component.translatable("message.wyverncraft.wound_closed", title(part)));
    }

    private void tellHunters(Component news) {
        for (ServerPlayer hunter : ((ServerLevel) level()).players()) {
            if (wasStruckBy(hunter.getUUID()) && hunter.distanceToSqr(this) < SHARES_WITHIN * SHARES_WITHIN) {
                hunter.displayClientMessage(news, true);
            }
        }
    }

    private void tickWounds() {
        if (!isWounded()) {
            return;
        }
        wounds.tick();
        entityData.set(WOUNDED, wounds.mask());
        if (tickCount % BLEEDS_EVERY == 0) {
            for (BeastPart part : species.parts()) {
                if (isWounded(part)) {
                    Woundable.bleed((ServerLevel) level(), boxesOf(part).getFirst().getBoundingBox(), 2);
                }
            }
        }
    }

    private List<CreaturePart<?>> boxesOf(BeastPart part) {
        return Arrays.stream(body.boxes()).filter(box -> box.name().equals(part.name())).toList();
    }

    @Override
    public List<Wound> wounds() {
        return Arrays.stream(body.boxes()).filter(box -> wounds.isFree(species.part(box.name()))).map(box -> new Wound(box.name(), box)).toList();
    }

    @Override
    public boolean isWoundedAt(Entity box) {
        return box instanceof CreaturePart<?> part && isAlive() && wounds.isOpen(species.part(part.name()));
    }

    @Override
    public void seizeWound(String part, int ticks) {
        wounds.seize(species.part(part), ticks);
    }

    @Override
    public void burstWound(String part) {
        wounds.close(species.part(part));
        entityData.set(WOUNDED, wounds.mask());
        boxesOf(species.part(part)).forEach(box -> Woundable.bleed((ServerLevel) level(), box.getBoundingBox(), 40));
    }

    /** Only for the parts: a hunter with the skill for it does not hurt the beast more. */
    private static float breaking(DamageSource source) {
        return source instanceof Strike && source.getEntity() instanceof Player hunter ? Skills.value(hunter, SkillParameter.BREAKING) : 1;
    }

    private void breakPart(BeastPart part) {
        Vec3 at = part.severed() == null ? position(part) : find(part.severed().middle());
        entityData.set(BROKEN, breaks.mask());
        onBroken(part, at);
        if (part.severed() != null) {
            wounds.close(part);
            entityData.set(WOUNDED, wounds.mask());
            SeveredPart fallen = SeveredPart.fall(this, part.severed().type().get(), at);
            severed.put(part, fallen.getUUID());
            Hunt reservedTo = Hunts.of(this);
            if (reservedTo != null) {
                fallen.keepFor(reservedTo.hunters().keySet());
            }
        }
        share(part);
        hunt.stopFleeing();
        M next = dazedTicks > 0 ? null : whenBroken(part);
        if (next != null) {
            begin(next);
        }
    }

    /** Every hunter who hurt it, takes part in its hunt and is still there has their own part of it. What a severed part gives is on that part. */
    private void share(BeastPart part) {
        Component news = news(part);
        Hunt reservedTo = Hunts.of(this);
        for (ServerPlayer hunter : ((ServerLevel) level()).players()) {
            if (wasStruckBy(hunter.getUUID()) && (reservedTo == null || reservedTo.has(hunter.getUUID())) && hunter.isAlive()
                    && hunter.distanceToSqr(this) < SHARES_WITHIN * SHARES_WITHIN) {
                if (part.severed() != null) {
                    hunter.displayClientMessage(news, true);
                } else {
                    Rewards.give(hunter, this, loot(part.kind().name()), news);
                }
            }
        }
    }

    private ResourceKey<LootTable> loot(String what) {
        ResourceLocation name = EntityType.getKey(getType());
        return Rewards.table(name.withSuffix("_" + what));
    }

    @Nullable
    private SeveredPart fallen(BeastPart part) {
        UUID id = severed.get(part);
        return id != null && level() instanceof ServerLevel level && level.getEntity(id) instanceof SeveredPart fallen ? fallen : null;
    }

    /** What its hunters read when this part gives in. */
    protected Component news(BeastPart part) {
        return Component.translatable("message." + EntityType.getKey(getType()).getNamespace() + ".broken_" + part.kind());
    }

    /** The game would only look at the distance. See {@link #checkDespawn}. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // Territory and hunt

    @Override
    public BlockPos home() {
        return territory.home();
    }

    /** It has given up a chase and goes home. */
    public boolean isReturning() {
        return territory.isReturning();
    }

    public boolean isNatural() {
        return territory.isNatural();
    }

    @Override
    public Engagement engagement() {
        return territory.engagement();
    }

    @Override
    public boolean wasStruckBy(UUID player) {
        return territory.wasStruckBy(player);
    }

    @Override
    public boolean canBeReserved() {
        return territory.canBeReserved();
    }

    @Override
    public void setForContract() {
        territory.setForContract();
    }

    @Override
    public void wonBy(List<UUID> hunters) {
        carvings.keepFor(hunters);
        Carving.showToAll(this, this);
        for (BeastPart part : severed.keySet()) {
            SeveredPart fallen = fallen(part);
            if (fallen != null) {
                fallen.keepFor(hunters);
            }
        }
    }

    /** Neither somebody who does not take part in its hunt nor somebody out of its territory. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && !isReturning() && (level().isClientSide || Hunts.mayFight(this, target));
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

    /** Peace removes the beast, not what is already dead. */
    @Override
    public void checkDespawn() {
        if (isAlive()) {
            super.checkDespawn();
            if (!isRemoved() && territory.isForgotten()) {
                discard();
            }
        }
    }

    // Death

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel level) {
            entityData.set(MOVE, 0);
            entityData.set(THOUGHT, 0);
            wounds.mend();
            entityData.set(WOUNDED, 0);
            Dwellers.of(level).gone(this);
            Hunts.onKilled(this);
            for (BeastPart part : severed.keySet()) {
                SeveredPart fallen = fallen(part);
                if (fallen != null) {
                    fallen.ownerDied(species.goneTicks());
                }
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
        dying(corpseTicks);
        if (corpseTicks % CORPSE_SYNC_TICKS == 1) {
            entityData.set(CORPSE, corpseTicks);
        }
        if (corpseTicks >= species.goneTicks()) {
            remove(RemovalReason.KILLED);
        }
    }

    /** From 1 to 0 at the very end of the body. */
    public float opacity(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((species.goneTicks() - corpseTicks - partialTick) / FADE_TICKS, 0, 1) : 1;
    }

    /** Ticks since its death, 0 while it lives. */
    public float corpseTicks(float partialTick) {
        return isDeadOrDying() ? corpseTicks + partialTick : 0;
    }

    /** Everything is on the body and on what was cut. */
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

    /** Nobody is pushed by a body. */
    @Override
    protected void pushEntities() {
        if (isAlive()) {
            super.pushEntities();
        }
    }

    @Override
    public boolean isCarvable() {
        return isDeadOrDying() && !isRemoved() && corpseTicks >= species.poses().deathTicks() && corpseTicks < species.goneTicks() - FADE_TICKS;
    }

    @Override
    public List<AABB> carvingBoxes() {
        return body.places();
    }

    @Override
    public Carvings carvings() {
        return carvings;
    }

    @Override
    public ResourceKey<LootTable> carvingLoot() {
        return loot("body");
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
        M move = move();
        T thought = thought();
        float looks = 1;
        if (isDeadOrDying()) {
            species.poses().death(corpseTicks + partialTick, out);
            looks = 0;
        } else if (move != null) {
            float ticks = stateTicks + partialTick;
            species.poses().move(move, ticks, out);
            looks = Mth.clamp(Math.max(1 - ticks / 5, 1 - (move.move().ticks() - ticks) / 5), 0, 1);
        } else if (thought != null) {
            species.poses().thought(thought, stateTicks + partialTick, thoughtLength(), out);
        } else {
            Arrays.fill(out, 0);
        }
        species.poses().look(Mth.wrapDegrees(headYaw), headPitch, looks, out);
    }

    /** Degrees that the whole body has turned to the left during a move. */
    public float turned(float partialTick) {
        M move = move();
        return move == null || isDeadOrDying() ? 0 : (float) move.turn(stateTicks + partialTick);
    }

    @Override
    public List<WheelPart> wheel() {
        return species.wheel();
    }

    @Override
    public boolean isBroken(WheelPart part) {
        BeastPart ours = species.part(part.name());
        return ours != null && isBroken(ours);
    }

    @Override
    public boolean isWounded(WheelPart part) {
        BeastPart ours = species.part(part.name());
        return ours != null && isWounded(ours);
    }

    /** The middle of what to aim at to hit this part, on both sides, whatever the beast is doing. */
    public Vec3 position(BeastPart part) {
        for (CreaturePart<?> box : body.boxes()) {
            if (box.name().equals(part.name())) {
                return box.getBoundingBox().getCenter();
            }
        }
        throw new IllegalArgumentException(part.name());
    }

    private void placeParts() {
        body.resize(getScale());
        pose(0, yHeadRot - yBodyRot, getXRot(), pose);
        skeleton.take(pose, turned(0));
        int next = 0;
        for (BeastPart part : species.parts()) {
            boolean broken = isBroken(part);
            for (BeastPart.Box box : part.boxes()) {
                body.place(next++, toWorld(skeleton.middle(box, broken)));
            }
        }
    }

    /** Where this place of a bone is in the world, in the pose of this tick. */
    protected final Vec3 find(BeastPart.Point at) {
        return toWorld(skeleton.find(at));
    }

    /** @param at from its feet, in blocks of the ordinary one: to the left, up, forward */
    private Vec3 toWorld(Vector3f at) {
        double scale = getScale();
        return MultipartBody.toWorld(this, at.x * scale, at.y * scale, at.z * scale);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        placeParts();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        body.follow(id);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return body.boxes();
    }

    /** Players aim at the parts. */
    @Override
    public boolean isPickable() {
        return false;
    }

    /** The head and the tail go well out of the box, and what is drawn a little out of the parts. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB all = getBoundingBox();
        for (AABB part : body.places()) {
            all = all.minmax(part);
        }
        return all.inflate(1.8 * getScale());
    }
}
