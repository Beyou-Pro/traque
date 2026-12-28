package dev.wyverncraft.harm;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.harm.rules.Wounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

import java.util.function.Supplier;

/** The wounds that claws leave: they take health until they close. {@link Wounds} holds every number. The server decides. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Bleeding {
    private static final class Effect extends MobEffect {
        Effect() {
            super(MobEffectCategory.HARMFUL, 0xB3161C);
        }
    }

    private record State(Wounds wounds, Vec3 at) {
        static final State NONE = new State(Wounds.NONE, Vec3.ZERO);
    }

    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final DeferredHolder<MobEffect, MobEffect> EFFECT = EFFECTS.register("bleeding", Effect::new);
    /** Not saved. */
    private static final Supplier<AttachmentType<State>> STATE = ATTACHMENTS.register("wounds", () -> AttachmentType.builder(() -> State.NONE).build());
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Wyverncraft.id("bleeding"));

    private static final int TICKS_PER_LOSS = 20;
    /** Moving less than this in one tick is staying still. */
    private static final double STILL = 0.01;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.06f), 1);

    private Bleeding() {}

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
        ATTACHMENTS.register(modBus);
    }

    public static boolean isBleeding(LivingEntity creature) {
        return creature.hasEffect(EFFECT);
    }

    /**
     * Claws have just hurt this player.
     *
     * @param broken forelegs whose claws are gone
     */
    public static void claw(ServerPlayer player, boolean fury, int broken) {
        Wounds wounds = player.getData(STATE).wounds().hit(player.level().getGameTime());
        if (wounds.opens(fury, broken)) {
            boolean already = isBleeding(player);
            wounds = Wounds.NONE;
            player.addEffect(new MobEffectInstance(EFFECT, Wounds.BLEEDS));
            if (!already) {
                player.displayClientMessage(Component.translatable("message.wyverncraft.bleeding"), true);
                player.playNotifySound(SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, player.getSoundSource(), 1, 0.6f);
            }
        }
        player.setData(STATE, new State(wounds, player.position()));
    }

    private static void close(ServerPlayer player) {
        player.removeEffect(EFFECT);
        player.setData(STATE, State.NONE);
        player.displayClientMessage(Component.translatable("message.wyverncraft.bleeding_closed"), true);
        player.playNotifySound(SoundEvents.WOOL_PLACE, player.getSoundSource(), 1, 0.8f);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || !isBleeding(player)) {
            return;
        }
        State before = player.getData(STATE);
        boolean still = player.isShiftKeyDown() && player.position().distanceToSqr(before.at) < STILL * STILL;
        Wounds wounds = before.wounds.rest(still);
        player.setData(STATE, new State(wounds, player.position()));
        if (wounds.closes()) {
            close(player);
        } else if (player.tickCount % TICKS_PER_LOSS == 0 && !player.getAbilities().invulnerable) {
            lose(player, Wounds.loss(isStraining(player)));
        }
    }

    /** Runs or attacks. */
    private static boolean isStraining(Player player) {
        Stance stance = Combat.get(player).stance();
        return player.isSprinting() || stance == Stance.CHARGING || stance == Stance.ATTACKING;
    }

    /** Without a blow: it must neither push, nor cover the next real one. */
    private static void lose(ServerPlayer player, float amount) {
        player.serverLevel().sendParticles(BLOOD, player.getX(), player.getY(0.5), player.getZ(), 8, 0.2, 0.3, 0.2, 0);
        if (player.getHealth() > amount) {
            player.setHealth(player.getHealth() - amount);
        } else {
            player.hurt(player.damageSources().source(DAMAGE), amount);
        }
    }

    @SubscribeEvent
    static void onEaten(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && isBleeding(player) && event.getItem().is(Tags.Items.FOODS_COOKED_MEAT)) {
            close(player);
        }
    }
}
