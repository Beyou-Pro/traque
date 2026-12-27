package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.HitZones;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/** A part of a creature that can be aimed at. The creature moves it, and decides what a hit does. */
public final class CreaturePart<T extends LivingEntity & CreaturePart.Owner> extends PartEntity<T> {
    public interface Owner {
        /** @param amount what this part lets through */
        boolean hurt(CreaturePart<?> part, DamageSource source, float amount);
    }

    private final BodyPart kind;
    @Nullable
    private final BeastPart target;
    private final EntityDimensions ordinary;
    private EntityDimensions size;

    public CreaturePart(T creature, BodyPart kind, float width, float height) {
        this(creature, kind, null, width, height);
    }

    public CreaturePart(T creature, BeastPart target, float width, float height) {
        this(creature, target.kind(), target, width, height);
    }

    private CreaturePart(T creature, BodyPart kind, @Nullable BeastPart target, float width, float height) {
        super(creature);
        this.kind = kind;
        this.target = target;
        this.ordinary = this.size = EntityDimensions.scalable(width, height);
        refreshDimensions();
    }

    /** Which part of the beast it belongs to: the same on both sides. Null for what is not a beast. */
    @Nullable
    public BeastPart target() {
        return target;
    }

    /** This many times the size it was made with. */
    void resize(float scale) {
        size = ordinary.scale(scale);
        refreshDimensions();
    }

    public BodyPart kind() {
        return kind;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Our own attacks have already counted the zone.
        return getParent().hurt(this, source, source instanceof Strike ? amount
                : amount * Zones.of(getParent(), kind).of(Zones.type(source)) / HitZones.ORDINARY);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return getParent().interact(player, hand);
    }

    @Override
    public ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    /** Neither the crosshair, an arrow nor a step is stopped by what is dead. */
    @Override
    public boolean isPickable() {
        return getParent().isAlive();
    }

    /** The creature itself is already caught in it. */
    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
