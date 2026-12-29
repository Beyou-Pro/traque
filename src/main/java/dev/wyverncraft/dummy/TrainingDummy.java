package dev.wyverncraft.dummy;

import dev.wyverncraft.beast.WoundConfig;
import dev.wyverncraft.beast.Woundable;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.PhysicalType;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

/** A target that never moves nor dies, and tells hunters how hard they hit. */
public class TrainingDummy extends LivingEntity implements Woundable {
    private static final EntityDataAccessor<Boolean> WOUNDED = SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.BOOLEAN);
    private static final String WOUNDS_TAG = "Wounds";
    /** Once closed, its wound comes back this much later. */
    private static final int WOUND_BACK = 5 * SharedConstants.TICKS_PER_SECOND, BLEEDS_EVERY = 6;

    /** Its wound takes as many blows as one of a beast with this health. */
    private static final float LIKE_A_BEAST = 500;

    private HitSeries series = new HitSeries();
    private UUID lastAttacker;
    /** Whether a wound opens on it again and again, to try the focus attack. */
    private boolean wounds;
    private boolean seized;
    /** Ordinary blows on the open wound. */
    private float woundDamage;
    /** Ticks before the seized wound closes, or before the next one opens. */
    private int woundTicks;

    public TrainingDummy(EntityType<? extends TrainingDummy> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    /** The hits of the current series, for the summary and the tests. */
    public HitSeries series() {
        return series;
    }

    // Damage

    /** Only attacks count: a wall, a cactus or lava would fill the screen with numbers. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.getEntity() == null || super.isInvulnerableTo(source);
    }

    /** Infinite damage would turn the game's own sums into "not a number", for this hit and all the next ones. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return amount >= 0 && super.hurt(source, Math.min(amount, Float.MAX_VALUE));
    }

    /** Called once per hit with what it really took off. Being healed here, the dummy is never seen dead. */
    @Override
    public void onDamageTaken(DamageContainer hit) {
        setHealth(getMaxHealth());
        float damage = hit.getNewDamage();
        if (!(damage > 0)) {
            return;
        }
        series.add(damage, tickCount);
        DamageShown shown = shown(hit.getSource(), damage);
        if (hit.getSource().getEntity() instanceof ServerPlayer player) {
            lastAttacker = player.getUUID();
            player.displayClientMessage(describe(shown), true);
        }
        PacketDistributor.sendToPlayersTrackingEntity(this, shown);
        if (isWounded() && !seized && (woundDamage += damage) >= WoundConfig.limits(LIKE_A_BEAST).holds()) {
            closeWound();
            playSound(SoundEvents.SLIME_BLOCK_BREAK, 1, 0.6f);
        }
    }

    private DamageShown shown(DamageSource source, float dealt) {
        if (source instanceof Strike strike && strike.damage.total() > 0) {
            // What was held back is held back from both kinds of damage alike.
            float share = dealt / strike.damage.total();
            return new DamageShown(getId(), strike.part, strike.type, strike.zone, strike.damage.physical() * share,
                    strike.element, strike.damage.elemental() * share, strike.damage.critical());
        }
        PhysicalType type = Zones.type(source);
        return new DamageShown(getId(), struck(), type, Zones.of(this, struck()).of(type), dealt, null, 0, Critical.NONE);
    }

    private static Component describe(DamageShown shown) {
        var physical = HitSeries.format(shown.physical());
        var blow = shown.element() == null
                ? Component.translatable("message.wyverncraft.blow", Names.text(shown.part()), physical, Names.text(shown.physicalType()))
                : Component.translatable("message.wyverncraft.elemental_blow", Names.text(shown.part()), physical, Names.text(shown.physicalType()),
                        HitSeries.format(shown.elemental()), Names.text(shown.element()));
        return shown.critical() == Critical.NONE ? blow : blow.append(", ").append(Names.text(shown.critical()));
    }

    /** The part being hurt right now. This dummy is all of a piece. */
    protected BodyPart struck() {
        return BodyPart.BODY;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && series.isOver(tickCount)) {
            ServerPlayer player = lastAttacker == null ? null : getServer().getPlayerList().getPlayer(lastAttacker);
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.wyverncraft.training_summary",
                        HitSeries.format(series.total()), series.hits(), HitSeries.format(series.perSecond())), true);
            }
            series = new HitSeries();
            lastAttacker = null;
        }
        if (!level().isClientSide && wounds) {
            tickWound();
        }
    }

    // Wounds

    /** Whether its wound is open, on both sides. */
    public boolean isWounded() {
        return entityData.get(WOUNDED);
    }

    /** Turns on or off the wound that always comes back. */
    public void setWounds(boolean wounds) {
        this.wounds = wounds;
        seized = false;
        woundDamage = 0;
        woundTicks = 0;
        entityData.set(WOUNDED, wounds);
    }

    private void tickWound() {
        if (woundTicks > 0 && --woundTicks == 0) {
            if (seized) {
                closeWound();
            } else {
                entityData.set(WOUNDED, true);
                playSound(SoundEvents.TURTLE_EGG_CRACK, 1, 0.6f);
            }
        }
        if (isWounded() && tickCount % BLEEDS_EVERY == 0) {
            Woundable.bleed((ServerLevel) level(), getBoundingBox(), 1);
        }
    }

    private void closeWound() {
        seized = false;
        woundDamage = 0;
        woundTicks = WOUND_BACK;
        entityData.set(WOUNDED, false);
    }

    @Override
    public List<Wound> wounds() {
        return isWounded() && !seized ? List.of(new Wound(BodyPart.BODY.name(), this)) : List.of();
    }

    @Override
    public boolean isWoundedAt(Entity box) {
        return isWounded();
    }

    @Override
    public void seizeWound(String part, int ticks) {
        if (isWounded()) {
            seized = true;
            woundTicks = ticks;
        }
    }

    @Override
    public void burstWound(String part) {
        closeWound();
        Woundable.bleed((ServerLevel) level(), getBoundingBox(), 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WOUNDED, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(WOUNDS_TAG, wounds);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setWounds(tag.getBoolean(WOUNDS_TAG));
    }

    @Override
    public void kill() {
        remove(RemovalReason.KILLED);
        gameEvent(GameEvent.ENTITY_DIE);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    // Pick up

    protected Item item() {
        return TrainingDummies.ITEM.get();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || isRemoved()) {
            return InteractionResult.PASS;
        }
        if (!player.isSecondaryUseActive()) {
            if (!level().isClientSide) {
                setWounds(!wounds);
                playSound(SoundEvents.LEVER_CLICK, 0.6f, 0.9f);
                player.displayClientMessage(wounds ? Component.translatable("message.wyverncraft.dummy_wounds", Component.keybind("key.wyverncraft.focus"))
                        : Component.translatable("message.wyverncraft.dummy_whole"), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            player.setItemInHand(hand, asItem());
            playSound(SoundEvents.WOOD_BREAK);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private ItemStack asItem() {
        var stack = new ItemStack(item());
        if (hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, getCustomName());
        }
        return stack;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(item());
    }

    // Never moves

    @Override
    public void travel(Vec3 input) {}

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    // Plain wood, without equipment

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOOD_HIT;
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return List.of();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }
}
