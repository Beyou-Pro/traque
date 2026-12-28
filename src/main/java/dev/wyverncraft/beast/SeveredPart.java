package dev.wyverncraft.beast;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.carving.Carcass;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.Carvings;
import dev.wyverncraft.beast.carving.Rewards;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * What was cut off a great beast, lying on the ground until it is carved or fades away. One carving gives the loot table
 * {@code beast/<name of the entity>}. Usable as it is for the entity type of an addon.
 */
@AddonApi
public class SeveredPart extends Entity implements Carcass {
    public static final int CARVINGS = 1;
    /** While its owner lives. Its death leaves this as long as the body. */
    public static final int TICKS = 5 * 60 * 20;

    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(SeveredPart.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> FADING = SynchedEntityData.defineId(SeveredPart.class, EntityDataSerializers.BOOLEAN);
    private static final String SCALE_TAG = "Scale", LEFT_TAG = "TicksLeft";

    private final Carvings carvings = new Carvings(CARVINGS);
    private int ticksLeft = TICKS;
    /** Client side. */
    private int faded;

    public SeveredPart(EntityType<? extends SeveredPart> type, Level level) {
        super(type, level);
    }

    /** Puts it where the part was, thrown backwards a little. Server side. */
    static SeveredPart fall(GreatBeast<?, ?> from, EntityType<? extends SeveredPart> type, Vec3 at) {
        SeveredPart part = type.create(from.level());
        part.entityData.set(SCALE, from.getScale());
        part.moveTo(at.x, Math.max(at.y - part.getBbHeight() / 2, from.getY()), at.z, from.getYRot(), 0);
        part.setDeltaMovement(Vec3.directionFromRotation(0, from.getYRot() + 180).scale(0.12).add(0, 0.25, 0));
        from.level().addFreshEntity(part);
        return part;
    }

    /** How it sounds on the ground. */
    protected void land() {
        playSound(SoundEvents.MUD_FALL, 1.5f, 0.6f);
    }

    /** Its owner has just died: from now on both last as long. */
    void ownerDied(int ticks) {
        ticksLeft = ticks;
    }

    /** Only for those who hunted its owner. */
    void keepFor(Collection<UUID> hunters) {
        carvings.keepFor(hunters);
        Carving.showToAll(this, this);
    }

    public float getScale() {
        return entityData.get(SCALE);
    }

    /** From 1 to 0 at the very end. */
    public float opacity(float partialTick) {
        return entityData.get(FADING) ? Math.max(0, 1 - (faded + partialTick) / GreatBeast.FADE_TICKS) : 1;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SCALE, 1f).define(FADING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SCALE.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(getScale());
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    public void tick() {
        super.tick();
        boolean fell = !onGround();
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(onGround() ? 0.6 : 0.98, 0.98, onGround() ? 0.6 : 0.98));
        if (level().isClientSide) {
            faded += entityData.get(FADING) ? 1 : 0;
            return;
        }
        if (fell && onGround() && tickCount > 1 && fallDistance == 0 && tickCount < 100) {
            land();
        }
        ticksLeft--;
        entityData.set(FADING, ticksLeft <= GreatBeast.FADE_TICKS);
        if (ticksLeft <= 0) {
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat(SCALE_TAG, getScale());
        tag.putInt(LEFT_TAG, ticksLeft);
        carvings.save(tag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(SCALE_TAG, CompoundTag.TAG_ANY_NUMERIC)) {
            entityData.set(SCALE, tag.getFloat(SCALE_TAG));
        }
        ticksLeft = tag.contains(LEFT_TAG, CompoundTag.TAG_ANY_NUMERIC) ? tag.getInt(LEFT_TAG) : TICKS;
        carvings.load(tag);
    }

    // Carving

    @Override
    public boolean isCarvable() {
        return isAlive() && !entityData.get(FADING);
    }

    @Override
    public List<AABB> carvingBoxes() {
        return List.of(getBoundingBox());
    }

    @Override
    public Carvings carvings() {
        return carvings;
    }

    @Override
    public ResourceKey<LootTable> carvingLoot() {
        return Rewards.table(EntityType.getKey(getType()));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        Carving.showTo(player, this, this);
    }
}
