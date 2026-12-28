package dev.wyverncraft.hub.folk;

import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.hub.folk.rules.Gaze;
import dev.wyverncraft.hub.folk.rules.Order;
import dev.wyverncraft.hub.folk.rules.Role;
import net.minecraft.core.BlockPos;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/**
 * Somebody who works at the hub. They stay where they were put, turned the way they were put: only the head follows who comes close. What they do for
 * a hunter depends on their role.
 */
public final class Townsfolk extends Mob implements Merchant {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Townsfolk.class, EntityDataSerializers.INT);
    private static final String ROLE_TAG = "Role";
    /** Beyond the reach of the hunter, like the chests of the game. */
    private static final double LEEWAY = 4;
    private static final int FORGE_WITHIN = 6, STIR_TICKS = 10, STEAM_TICKS = 6;

    private static Challenge challenge = (hunter, champion) -> {};

    /** Ticks left to the dish that is being made. Not saved: the order is with the hunter. */
    private int cooking;
    @Nullable
    private MerchantOffers offers;

    public Townsfolk(EntityType<? extends Townsfolk> type, Level level) {
        super(type, level);
        // The game gives them a small random turn, which would stay.
        setYRot(0);
        lookControl = new LookControl(this) {
            @Override
            public void tick() {
                look();
            }
        };
    }

    /** The only thing to call for the arm wrestling to begin with a right click on the champion. */
    public static void onChallenge(Challenge begin) {
        challenge = begin;
    }

    // The role

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
    }

    public Role role() {
        return Role.values()[Math.floorMod(entityData.get(ROLE), Role.values().length)];
    }

    public void setRole(Role role) {
        entityData.set(ROLE, role.ordinal());
        offers = null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString(ROLE_TAG, Names.of(role()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        for (Role role : Role.values()) {
            if (Names.of(role).equals(tag.getString(ROLE_TAG))) {
                setRole(role);
            }
        }
    }

    /** Also what floats above the head. */
    @Override
    protected Component getTypeName() {
        return Component.translatable("role.wyverncraft." + Names.of(role()));
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return Folk.EGGS.get(role()).toStack();
    }

    /** Without the rest of the game: nobody here is left-handed. An egg is meant for who stands in front. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group) {
        Player placer = reason == MobSpawnType.SPAWN_EGG ? level.getNearestPlayer(this, 10) : null;
        if (placer != null) {
            setYRot(Gaze.yaw(placer.getX() - getX(), placer.getZ() - getZ()));
            setYHeadRot(getYRot());
        }
        return group;
    }

    // What they do

    /** Not {@code mobInteract}: before it, the game would use the name tag or the egg in the hand. */
    @Override
    public InteractionResult interactAt(Player player, Vec3 where, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.isAlive() || !isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer hunter) {
            serve(hunter);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void serve(ServerPlayer hunter) {
        switch (role()) {
            case SMITH -> openForge(hunter);
            case MERCHANT, ANGLER -> ShopMenu.open(hunter, this);
            case COOK -> hunter.openMenu(new SimpleMenuProvider((id, inventory, player) -> new CookMenu(id, inventory, this), getDisplayName()));
            case CHAMPION -> challenge.begin(hunter, this);
        }
    }

    /** Whether a menu opened by this player stays open. */
    boolean canServe(Player player) {
        return isAlive() && player.level() == level() && player.canInteractWithEntity(this, LEEWAY);
    }

    /** Only one that the hunter reaches too, or else its menu would close at once. */
    private void openForge(ServerPlayer hunter) {
        BlockPos here = blockPosition();
        BlockPos.betweenClosedStream(here.offset(-FORGE_WITHIN, -FORGE_WITHIN, -FORGE_WITHIN), here.offset(FORGE_WITHIN, FORGE_WITHIN, FORGE_WITHIN))
                .filter(pos -> pos.distSqr(here) <= FORGE_WITHIN * FORGE_WITHIN && level().getBlockState(pos).is(Forge.BLOCK.get())
                        && hunter.canInteractWithBlock(pos, LEEWAY))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(pos -> pos.distSqr(here)))
                .ifPresentOrElse(pos -> hunter.openMenu(level().getBlockState(pos).getMenuProvider(level(), pos)),
                        () -> hunter.displayClientMessage(Component.translatable("message.wyverncraft.no_forge"), true));
    }

    public boolean isCooking() {
        return cooking > 0;
    }

    void startCooking() {
        cooking = Order.COOKING_TICKS;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        updateSwingTime();
        if (cooking > 0 && level() instanceof ServerLevel level) {
            cooking--;
            if (cooking % STEAM_TICKS == 0) {
                Vec3 pot = position().add(calculateViewVector(0, getYRot()).scale(0.8));
                level.sendParticles(ParticleTypes.POOF, pot.x, pot.y + 1, pot.z, 1, 0.12, 0.05, 0.12, 0.01);
            }
            if (cooking % STIR_TICKS == 0) {
                swing(InteractionHand.MAIN_HAND);
                playSound(cooking == 0 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.CAMPFIRE_CRACKLE, 1, 1);
            }
        }
    }

    // The trading menu of the game. It asks for one customer at a time, which ShopMenu does without.

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) {
            offers = Shop.offers(registryAccess(), role());
        }
        return offers;
    }

    /** The offer is not told that it was used: the stock never ends. */
    @Override
    public void notifyTrade(MerchantOffer offer) {
        playSound(getNotifyTradeSound(), 0.6f, 1);
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.BUNDLE_DROP_CONTENTS;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {}

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return null;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {}

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    // Where they look

    private void look() {
        Player near = isCooking() ? null : level().getNearestPlayer(this, Gaze.NEAR);
        Vec3 way = near == null ? null : near.getEyePosition().subtract(getEyePosition());
        setYHeadRot(Gaze.turn(getYRot(), getYHeadRot(), way == null ? getYRot() : Gaze.yaw(way.x, way.z)));
        setXRot(Gaze.nod(getXRot(), isCooking() ? 30 : way == null ? 0 : Gaze.pitch(way.y, way.horizontalDistance())));
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    // Nothing hurts them, except a command and whoever builds

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.isCreativePlayer() || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    // Nothing moves them, not even their weight

    @Override
    public void travel(Vec3 input) {
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }
}
