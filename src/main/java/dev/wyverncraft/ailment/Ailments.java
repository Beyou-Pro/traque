package dev.wyverncraft.ailment;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.ailment.rules.Gauge;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.dummy.SparringDummy;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * What heavy blows add up to on a creature: stunned by those on its head, exhausted by all of them. Server side, and not saved. A great beast
 * falls, see {@link GreatBeast#stun}; any other creature stands there. A training dummy only shows it.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Ailments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Wyverncraft.ID);

    /**
     * @param pinned ticks during which it cannot move, without being stunned
     * @param then   ticks it is stunned for once that is over
     */
    private record State(Gauge stun, Gauge exhaustion, int pinned, int then) {
        private static final State NONE = new State(Gauge.EMPTY, Gauge.EMPTY, 0, 0);

        private State withStun(Gauge stun) {
            return new State(stun, exhaustion, pinned, then);
        }
    }

    private static final Supplier<AttachmentType<State>> STATE =
            ATTACHMENTS.register("ailments", () -> AttachmentType.builder(() -> State.NONE).build());
    public static final Supplier<SimpleParticleType> STAR = PARTICLES.register("stun_star", () -> new SimpleParticleType(false));

    private static final ResourceLocation SLOWED = Wyverncraft.id("exhausted");
    /** An exhausted creature stops this long, this often. */
    private static final int PAUSE_TICKS = 16, PAUSES_EVERY = 70;
    private static final int STARS = 3, STARS_EVERY = 2;

    private Ailments() {}

    public static void register(IEventBus modBus, ModContainer mod) {
        ATTACHMENTS.register(modBus);
        PARTICLES.register(modBus);
        AilmentConfig.install(mod);
    }

    /** The dragon does not live like the others, and the sparring dummy repeats its lesson whatever happens. */
    private static boolean canFeel(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof Player || entity instanceof EnderDragon || entity instanceof SparringDummy);
    }

    private static boolean isBoss(LivingEntity creature) {
        return creature instanceof GreatBeast<?, ?> || creature.getType().is(Tags.EntityTypes.BOSSES);
    }

    public static boolean isStunned(LivingEntity creature) {
        return creature.hasData(STATE) && creature.getData(STATE).stun.isActive();
    }

    public static boolean isExhausted(LivingEntity creature) {
        return creature.hasData(STATE) && creature.getData(STATE).exhaustion.isActive();
    }

    /** Whether it does nothing at all for now. A great beast that lies on the ground, or finishes a move, still has that to do. */
    public static boolean isStill(LivingEntity creature) {
        if (!creature.hasData(STATE)) {
            return false;
        }
        State state = creature.getData(STATE);
        boolean pausing = state.exhaustion.isActive() && state.exhaustion.left() % PAUSES_EVERY < PAUSE_TICKS;
        return creature instanceof GreatBeast<?, ?> beast ? beast.move() == null && beast.onGround() && (pausing || state.pinned > 0 || state.stun.isActive())
                : pausing || state.pinned > 0 || state.stun.isActive();
    }

    /** A blow on the head. */
    public static void stun(LivingEntity creature, float amount) {
        if (amount <= 0 || !canFeel(creature)) {
            return;
        }
        State state = creature.getData(STATE);
        Gauge next = state.stun.add(amount, AilmentConfig.stun(isBoss(creature)));
        creature.setData(STATE, state.withStun(next));
        if (next.isActive() && !state.stun.isActive()) {
            creature.level().playSound(null, creature.getX(), creature.getEyeY(), creature.getZ(), SoundEvents.BELL_BLOCK, creature.getSoundSource(), 1.5f, 0.6f);
            if (creature instanceof GreatBeast<?, ?> beast) {
                beast.stun(next.left());
            }
        }
    }

    /** Stunned at once, for this long: neither the blows before nor the next ones change. A longer stun goes on. */
    public static void stunFor(LivingEntity creature, int ticks) {
        if (ticks <= 0 || !canFeel(creature)) {
            return;
        }
        State state = creature.getData(STATE);
        int left = Math.max(state.stun.left(), ticks);
        creature.setData(STATE, state.withStun(new Gauge(state.stun.value(), state.stun.times(), left)));
        if (!state.stun.isActive()) {
            creature.level().playSound(null, creature.getX(), creature.getEyeY(), creature.getZ(), SoundEvents.BELL_BLOCK, creature.getSoundSource(), 1.5f, 0.6f);
        }
        if (creature instanceof GreatBeast<?, ?> beast) {
            beast.stun(left);
        }
    }

    /** It cannot move for this long, but nothing shows that it is stunned. To call again as long as something holds it. */
    public static void pin(LivingEntity creature, int ticks) {
        if (!canFeel(creature)) {
            return;
        }
        State state = creature.getData(STATE);
        creature.setData(STATE, new State(state.stun, state.exhaustion, ticks, state.then));
        if (creature instanceof GreatBeast<?, ?> beast) {
            beast.pinned();
        }
    }

    /** Stunned for this long as soon as nothing pins it any more. */
    public static void stunAfterPin(LivingEntity creature, int ticks) {
        State state = creature.getData(STATE);
        creature.setData(STATE, new State(state.stun, state.exhaustion, state.pinned, ticks));
    }

    /** Any blow. */
    public static void exhaust(LivingEntity creature, float amount) {
        if (amount <= 0 || !canFeel(creature)) {
            return;
        }
        State state = creature.getData(STATE);
        Gauge next = state.exhaustion.add(amount, AilmentConfig.exhaustion(isBoss(creature)));
        creature.setData(STATE, new State(state.stun, next, state.pinned, state.then));
        if (next.isActive() && !state.exhaustion.isActive()) {
            slow(creature, true);
        }
    }

    private static void slow(LivingEntity creature, boolean slowed) {
        var speed = creature.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SLOWED);
            if (slowed) {
                speed.addTransientModifier(new AttributeModifier(SLOWED, AilmentConfig.exhaustedSpeed() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Where a blow counts as one on the head: a part of the body, or what is around the eyes and above. */
    public static List<AABB> head(LivingEntity creature) {
        if (creature.isMultipartEntity()) {
            return Arrays.stream(creature.getParts()).filter(part -> part instanceof CreaturePart<?> ours && ours.kind().equals(BodyPart.HEAD))
                    .map(Entity::getBoundingBox).toList();
        }
        AABB box = creature.getBoundingBox();
        return List.of(box.setMinY(Math.max(box.minY, creature.getEyeY() - Math.max(0.25, 0.15 * creature.getBbHeight()))));
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity creature) || !(creature.level() instanceof ServerLevel level) || !creature.hasData(STATE)) {
            return;
        }
        State state = creature.getData(STATE);
        boolean boss = isBoss(creature);
        State next = new State(state.stun.tick(AilmentConfig.stun(boss)), state.exhaustion.tick(AilmentConfig.exhaustion(boss)),
                Math.max(0, state.pinned - 1), state.pinned > 1 ? state.then : 0);
        if (!next.equals(state)) {
            creature.setData(STATE, next);
        }
        if (state.exhaustion.isActive() && !next.exhaustion.isActive()) {
            slow(creature, false);
        }
        if (!creature.isAlive()) {
            return;
        }
        if (state.pinned == 1 && state.then > 0) {
            stunFor(creature, state.then);
        }
        if (next.stun.isActive() && creature.tickCount % STARS_EVERY == 0) {
            stars(level, creature);
        } else if (next.exhaustion.isActive() && creature.tickCount % 10 == 0) {
            AABB head = head(creature).stream().findFirst().orElse(creature.getBoundingBox());
            Vec3 mouth = head.getCenter();
            level.sendParticles(ParticleTypes.SPLASH, mouth.x, head.maxY, mouth.z, 4, head.getXsize() / 3, 0.1, head.getZsize() / 3, 0);
        }
    }

    /** They turn above its head. */
    private static void stars(ServerLevel level, LivingEntity creature) {
        AABB head = head(creature).stream().findFirst().orElse(creature.getBoundingBox());
        Vec3 centre = head.getCenter();
        double wide = 0.25 + Math.min(1.2, head.getXsize() / 2);
        for (int i = 0; i < STARS; i++) {
            double angle = creature.tickCount * 0.2 + i * Mth.TWO_PI / STARS;
            level.sendParticles(STAR.get(), centre.x + wide * Math.cos(angle), head.maxY + 0.35, centre.z + wide * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    /** One tick of a creature that does nothing. */
    public static void hold(Mob mob) {
        mob.getNavigation().stop();
        mob.setSpeed(0);
        mob.setXxa(0);
        mob.setYya(0);
        mob.setZza(0);
        mob.setJumping(false);
        if (mob instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
        }
    }

    /** Both gauges, for those who look at how it works. */
    public static List<Component> report(LivingEntity creature) {
        State state = creature.hasData(STATE) ? creature.getData(STATE) : State.NONE;
        boolean boss = isBoss(creature);
        return List.of(line("stun", state.stun, AilmentConfig.stun(boss)), line("exhaustion", state.exhaustion, AilmentConfig.exhaustion(boss)));
    }

    private static Component line(String name, Gauge gauge, Gauge.Limits limits) {
        return gauge.isActive() ? Component.translatable("baton.wyverncraft." + name + "_now", Mth.positiveCeilDiv(gauge.left(), 20))
                : Component.translatable("baton.wyverncraft." + name, (int) gauge.value(), (int) gauge.threshold(limits));
    }
}
