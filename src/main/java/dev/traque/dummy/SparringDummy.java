package dev.traque.dummy;

import dev.traque.Traque;
import dev.traque.beast.CreaturePart;
import dev.traque.beast.rules.BeastMove;
import dev.traque.beast.rules.BodyPart;
import dev.traque.beast.rules.SparringMove;
import dev.traque.beast.rules.SparringProgram;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatRules;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** A training dummy that hits back, as it has been told to. Asleep until a player hits it. */
public final class SparringDummy extends TrainingDummy implements CreaturePart.Owner {
    public static final ResourceKey<DamageType> BLOW = ResourceKey.create(Registries.DAMAGE_TYPE, Traque.id("sparring"));
    public static final ResourceKey<DamageType> CRUSHING = ResourceKey.create(Registries.DAMAGE_TYPE, Traque.id("crushing"));

    private static final EntityDataAccessor<Integer> PROGRAM =
            SynchedEntityData.defineId(SparringDummy.class, EntityDataSerializers.INT);
    private static final String PROGRAM_TAG = "Program";
    private static final SparringProgram[] PROGRAMS = SparringProgram.values();
    /** What a blow takes when there is nothing left to take. A power of two, so that no rounding remains. */
    private static final float SCRATCH = 1 / 64f;

    private static final float TURN_PER_TICK = 6;
    private static final double GIVE_UP_DISTANCE = 10;
    private static final int GIVE_UP_TICKS = 60;
    /** Where the blows come from. A wall below this height does not stop them. */
    private static final double SHOULDER_HEIGHT = 1.4;

    private static final Vec3 BODY_CENTRE = new Vec3(0, 0.95, 0);

    private final CreaturePart<SparringDummy> head = new CreaturePart<>(this, BodyPart.HEAD, 0.7f, 0.7f);
    private final CreaturePart<SparringDummy> body = new CreaturePart<>(this, BodyPart.BODY, 1.2f, 1.9f);
    private final CreaturePart<SparringDummy> rightWeight = new CreaturePart<>(this, BodyPart.ARM, 0.7f, 0.7f);
    private final CreaturePart<SparringDummy> leftWeight = new CreaturePart<>(this, BodyPart.ARM, 0.6f, 0.6f);
    private final CreaturePart<?>[] parts = {head, body, rightWeight, leftWeight};
    private Vec3 partsAt;
    private float partsYaw;
    /** The part being hurt right now. */
    private BodyPart struck = BodyPart.BODY;

    private boolean awake;
    @Nullable
    private SparringMove move;
    /** Since the attack began, or since the last one ended. */
    private int moveTicks;

    // Server only
    private ServerPlayer target;
    private int step, farTicks;
    private final IntSet touched = new IntOpenHashSet();

    public SparringDummy(EntityType<? extends SparringDummy> type, Level level) {
        super(type, level);
        // Both sides must give the parts the same ids, so they follow the one of the dummy.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    /** The current attack, or null at rest or asleep. */
    @Nullable
    public SparringMove move() {
        return move;
    }

    /** Ticks since the current attack began, 0 without one. */
    public float moveTicks(float partialTick) {
        return move == null ? 0 : moveTicks + partialTick;
    }

    public boolean isAwake() {
        return awake;
    }

    @Override
    protected Item item() {
        return TrainingDummies.SPARRING_ITEM.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (awake) {
            if (level().isClientSide) {
                if (move != null && ++moveTicks >= move.move().ticks()) {
                    rest();
                }
            } else {
                fight();
            }
        }
        if (awake || partsAt != position() || partsYaw != getYRot()) {
            placeParts();
        }
    }

    // Program

    /** Known by the clients at any time. */
    public SparringProgram program() {
        return PROGRAMS[Math.floorMod(entityData.get(PROGRAM), PROGRAMS.length)];
    }

    /** An attack that has begun goes to its end, then the new program starts at its beginning. */
    public void setProgram(SparringProgram program) {
        entityData.set(PROGRAM, program.ordinal());
        step = 0;
        if (move == null) {
            moveTicks = 0;
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) {
            return super.interact(player, hand);
        }
        if (!level().isClientSide) {
            setProgram(program().next());
            playSound(SoundEvents.LEVER_CLICK, 0.6f, 0.9f);
            player.displayClientMessage(Component.translatable("message.traque.sparring_program",
                    Component.translatable("program.traque." + program().name().toLowerCase(Locale.ROOT))), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PROGRAM, SparringProgram.CYCLE.ordinal());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString(PROGRAM_TAG, program().name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        String saved = tag.getString(PROGRAM_TAG);
        for (SparringProgram program : PROGRAMS) {
            if (program.name().equals(saved)) {
                setProgram(program);
            }
        }
    }

    // Attacks

    /** An attack always goes to its end, even when there is nobody left to aim at. */
    private void fight() {
        boolean lost = hasLostTarget();
        if (move == null && (lost || program() == SparringProgram.IDLE)) {
            sleep();
            return;
        }
        moveTicks++;
        if (move == null) {
            turn();
            if (moveTicks >= SparringMove.REST_TICKS) {
                begin(program().at(step++));
            }
            return;
        }
        BeastMove rules = move.move();
        if (moveTicks >= rules.ticks()) {
            rest();
            return;
        }
        if (moveTicks < rules.lockFrom() && !lost) {
            turn();
        }
        if (moveTicks == rules.hitsFrom()) {
            playSound(landingSound(move), 1, move == SparringMove.SPIN ? 0.5f : 0.8f);
        }
        if (rules.isHitting(moveTicks)) {
            strike(rules);
        }
    }

    private boolean hasLostTarget() {
        if (target == null || !target.isAlive() || target.isRemoved() || target.isSpectator() || target.level() != level()) {
            return true;
        }
        farTicks = distanceToSqr(target) > GIVE_UP_DISTANCE * GIVE_UP_DISTANCE ? farTicks + 1 : 0;
        return farTicks >= GIVE_UP_TICKS;
    }

    private void begin(SparringMove next) {
        move = next;
        moveTicks = 0;
        touched.clear();
        switch (next) {
            case SLAM -> playSound(SoundEvents.BARREL_OPEN, 1, 0.6f);
            case SPIN -> playSound(SoundEvents.CHAIN_PLACE, 1.2f, 0.6f);
            case CRUSH -> playSound(SoundEvents.RAID_HORN.value(), 1, 0.7f);
        }
        tellClients();
    }

    private static SoundEvent landingSound(SparringMove move) {
        return switch (move) {
            case SLAM -> SoundEvents.MACE_SMASH_GROUND;
            case SPIN -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case CRUSH -> SoundEvents.MACE_SMASH_GROUND_HEAVY;
        };
    }

    /** Clients do the same by themselves at the end of an attack. */
    private void rest() {
        move = null;
        moveTicks = 0;
    }

    private void wake(ServerPlayer player) {
        awake = true;
        target = player;
        step = 0;
        farTicks = 0;
        rest();
        tellClients();
    }

    private void sleep() {
        awake = false;
        target = null;
        rest();
        partsAt = null;
        tellClients();
    }

    private void turn() {
        double x = target.getX() - getX(), z = target.getZ() - getZ();
        if (x * x + z * z > 1e-4) {
            float wanted = (float) Math.toDegrees(Math.atan2(-x, z));
            setYRot(Mth.approachDegrees(getYRot(), wanted, TURN_PER_TICK));
            setYHeadRot(getYRot());
            setYBodyRot(getYRot());
        }
    }

    /** The whole dummy turns at once, on both sides. */
    @Override
    protected float tickHeadTurn(float yaw, float animStep) {
        yBodyRot = getYRot();
        return animStep;
    }

    private void strike(BeastMove rules) {
        double sin = Math.sin(getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(getYRot() * Mth.DEG_TO_RAD);
        for (Player player : level().players()) {
            double x = player.getX() - getX(), z = player.getZ() - getZ(), bottom = player.getY() - getY();
            // A roll only avoids the blow while it is safe: this one can still hit a moment later.
            if (!touched.contains(player.getId()) && player.isAlive() && !CombatRules.isInvulnerable(Combat.get(player))
                    && rules.hurts(moveTicks, x * cos + z * sin, z * cos - x * sin, player.getBbWidth() / 2,
                    bottom, bottom + player.getBbHeight()) && !isWallBefore(player)) {
                touched.add(player.getId());
                player.hurt(damageSources().source(rules.heavy() ? CRUSHING : BLOW, this), rules.damage());
            }
        }
    }

    private boolean isWallBefore(Player player) {
        Vec3 shoulder = position().add(0, SHOULDER_HEIGHT, 0);
        AABB box = player.getBoundingBox();
        Vec3 chest = new Vec3(player.getX(), Mth.clamp(shoulder.y, box.minY, box.maxY), player.getZ());
        return level().clip(new ClipContext(shoulder, chest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() != HitResult.Type.MISS;
    }

    /** Training never kills. Called once armour and effects have been counted, absorption comes next. */
    static void onBlow(LivingDamageEvent.Pre event) {
        if (event.getSource().getEntity() instanceof SparringDummy) {
            var player = event.getEntity();
            float most = Math.max(0, player.getHealth() - 1) + player.getAbsorptionAmount();
            if (most < SCRATCH && event.getNewDamage() > 0) {
                // It must still count as a blow, to throw a tired hunter too. The health ends where it was.
                player.setHealth(player.getHealth() + SCRATCH);
                most = SCRATCH;
            }
            event.setNewDamage(Math.min(event.getNewDamage(), most));
        }
    }

    // Network

    private SparringChanged message() {
        return new SparringChanged(getId(), awake, move, moveTicks);
    }

    private void tellClients() {
        PacketDistributor.sendToPlayersTrackingEntity(this, message());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (awake) {
            PacketDistributor.sendToPlayer(player, message());
        }
    }

    /** Client side. */
    void follow(SparringChanged message) {
        awake = message.awake();
        move = message.move();
        moveTicks = message.ticks();
        partsAt = null;
    }

    // Body parts

    @Override
    public boolean hurt(BodyPart part, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof Player)) {
            return hurt(source, amount);
        }
        struck = part;
        try {
            return hurt(source, amount * part.multiplier());
        } finally {
            struck = BodyPart.BODY;
        }
    }

    @Override
    protected BodyPart struck() {
        return struck;
    }

    @Override
    public void onDamageTaken(DamageContainer hit) {
        super.onDamageTaken(hit);
        if (!awake && program() != SparringProgram.IDLE && hit.getNewDamage() > 0
                && hit.getSource().getEntity() instanceof ServerPlayer player) {
            wake(player);
        }
    }

    private void placeParts() {
        partsAt = position();
        partsYaw = getYRot();
        SparringPose pose = !awake ? SparringPose.ASLEEP : move == null ? SparringPose.READY : SparringPose.at(move, moveTicks);
        place(head, pose.head());
        place(body, BODY_CENTRE);
        place(rightWeight, pose.right());
        place(leftWeight, pose.left());
    }

    /** @param centre blocks to the left of the dummy, up, forward */
    private void place(CreaturePart<?> part, Vec3 centre) {
        double sin = Math.sin(getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(getYRot() * Mth.DEG_TO_RAD);
        part.setOldPosAndRot();
        part.setPos(getX() + centre.x * cos - centre.z * sin, getY() + centre.y - part.getBbHeight() / 2, getZ() + centre.x * sin + centre.z * cos);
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
}
