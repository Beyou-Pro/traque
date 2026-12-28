package dev.wyverncraft.hub.social;

import dev.wyverncraft.hub.rules.Bout;
import dev.wyverncraft.hub.rules.Rival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Two arms on one barrel, or one hunter who waits for somebody. Server side. */
final class Match {
    /** From the middle of the barrel to the middle of a hunter. The animations count on it. */
    private static final double STANDS = 0.9;
    /** Blocks out of place that count as leaving. */
    private static final double STRAYS = 0.75;
    private static final double SEEN_FROM = 48, RESULT_FROM = 16;
    /** Ticks between two messages to the clients. */
    private static final int NEWS = 2;
    /** The hands stay on the wood for a moment, so that everybody sees who won. */
    private static final int SHOWN_TICKS = 20;
    private static final int EFFORT_TICKS = 8;

    /** @param spot where the feet are, null for whoever does not have to stay on one */
    record Arm(LivingEntity body, @Nullable Vec3 spot) {
        private boolean isGone(BlockPos barrel, ServerLevel level) {
            if (!body.isAlive() || body.isRemoved() || body.level() != level || body instanceof ServerPlayer player && player.isShiftKeyDown()) {
                return true;
            }
            return spot == null ? !body.position().closerThan(barrel.getBottomCenter(), Footing.REACH) : !body.position().closerThan(spot, STRAYS);
        }
    }

    private final ServerLevel level;
    final BlockPos barrel;
    /** From the first one to the second one. */
    final Direction facing;
    final Arm first;
    @Nullable
    private Arm second;
    private Bout bout;
    /** Presses for the second one if nobody does. */
    @Nullable
    private Rival rival;
    private int age, shown;
    private boolean pulled;

    /** One hunter who waits. */
    Match(BlockPos barrel, Direction facing, LivingEntity waiting) {
        this.level = (ServerLevel) waiting.level();
        this.barrel = barrel;
        this.facing = facing;
        this.first = new Arm(waiting, null);
    }

    private Match(BlockPos barrel, Direction facing, Arm first, Arm second, @Nullable Rival rival) {
        this.level = (ServerLevel) first.body().level();
        this.barrel = barrel;
        this.facing = facing;
        this.first = first;
        this.second = second;
        this.rival = rival;
        this.bout = new Bout();
    }

    /** Puts the hunters in their places. An opponent who is not a hunter stays where they are. */
    static Match begin(BlockPos barrel, Direction facing, ServerPlayer first, LivingEntity second, @Nullable Rival rival) {
        Match match = new Match(barrel, facing, hold(first, barrel, facing), second instanceof ServerPlayer hunter ? hold(hunter, barrel, facing.getOpposite())
                : new Arm(second, null), rival);
        if (match.second.spot() == null) {
            float yaw = facing.getOpposite().toYRot();
            second.setYRot(yaw);
            second.setYBodyRot(yaw);
            second.setYHeadRot(yaw);
        }
        match.show(true);
        return match;
    }

    private static Arm hold(ServerPlayer hunter, BlockPos barrel, Direction facing) {
        Vec3 floor = Footing.on(hunter.level(), barrel.relative(facing.getOpposite()));
        Vec3 middle = barrel.getBottomCenter().relative(facing.getOpposite(), STANDS);
        Vec3 spot = new Vec3(middle.x, floor.y, middle.z);
        hunter.stopRiding();
        hunter.stopUsingItem();
        hunter.closeContainer();
        hunter.stopFallFlying();
        if (hunter.getAbilities().flying) {
            hunter.getAbilities().flying = false;
            hunter.onUpdateAbilities();
        }
        hunter.setDeltaMovement(Vec3.ZERO);
        hunter.connection.teleport(spot.x, spot.y, spot.z, facing.toYRot(), 15);
        Social.hold(hunter, new Social.Held(barrel, facing));
        return new Arm(hunter, spot);
    }

    boolean isWaiting() {
        return second == null;
    }

    boolean has(LivingEntity body) {
        return first.body() == body || second != null && second.body() == body;
    }

    void press(ServerPlayer hunter) {
        if (bout != null) {
            pulled |= bout.press(first.body() == hunter ? Bout.Side.FIRST : Bout.Side.SECOND);
        }
    }

    /** @return whether it goes on */
    boolean tick() {
        age++;
        boolean here = level.getBlockState(barrel).getBlock() instanceof BarrelBlock;
        if (isWaiting()) {
            if (here && !first.isGone(barrel, level)) {
                return true;
            }
            ArmWrestling.tell(first.body(), "left");
            return false;
        }
        if (!here) {
            free();
            return false;
        }
        if (bout.phase() == Bout.Phase.OVER) {
            if (++shown < SHOWN_TICKS && !first.isGone(barrel, level) && !second.isGone(barrel, level)) {
                show(true);
                return true;
            }
            free();
            return false;
        }
        if (first.isGone(barrel, level) || second.isGone(barrel, level)) {
            giveUp(first.isGone(barrel, level) ? first.body() : second.body());
            return false;
        }
        if (rival != null && bout.phase() == Bout.Phase.PULLING && rival.tick()) {
            pulled |= bout.press(Bout.Side.SECOND);
        }
        if (bout.phase() == Bout.Phase.COUNTDOWN && bout.left() % 20 == 0) {
            sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1, 0.8f);
        }
        var before = bout.phase();
        bout.tick();
        if (bout.phase() == Bout.Phase.OVER) {
            finish();
        } else if (bout.phase() != before) {
            sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1, 1);
        } else if (pulled && age % EFFORT_TICKS == 0) {
            pulled = false;
            effort();
        }
        if (age % NEWS == 0 || bout.phase() != before) {
            show(true);
        }
        return true;
    }

    /** Whoever leaves loses, unless it was already over. */
    void giveUp(LivingEntity loser) {
        if (bout.phase() != Bout.Phase.OVER) {
            bout.forfeit(first.body() == loser ? Bout.Side.FIRST : Bout.Side.SECOND);
            LivingEntity winner = first.body() == loser ? second.body() : first.body();
            settle();
            announce(Component.translatable("message.wyverncraft.wrestling_given_up", loser.getDisplayName(), winner.getDisplayName()));
        }
        free();
    }

    private void finish() {
        settle();
        LivingEntity a = first.body(), b = second.body();
        if (bout.winner() == null) {
            announce(Component.translatable("message.wyverncraft.wrestling_draw", a.getDisplayName(), b.getDisplayName()));
            return;
        }
        boolean firstWins = bout.winner() == Bout.Side.FIRST;
        announce(Component.translatable("message.wyverncraft.wrestling_won", (firstWins ? a : b).getDisplayName(), (firstWins ? b : a).getDisplayName()));
        sound(SoundEvents.BARREL_CLOSE, 1, 0.8f);
        sound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
        particles(ParticleTypes.CRIT, top(), 16, 0.3, 0.05);
        particles(ParticleTypes.HAPPY_VILLAGER, (firstWins ? a : b).getEyePosition().add(0, 0.4, 0), 8, 0.3, 0);
    }

    /** The next opponent of the computer is as strong as the wins in a row deserve. */
    private void settle() {
        if (rival != null && bout.winner() != null) {
            first.body().setData(Social.STREAK, bout.winner() == Bout.Side.FIRST ? first.body().getData(Social.STREAK) + 1 : 0);
        }
    }

    private void free() {
        for (Arm arm : new Arm[] {first, second}) {
            if (arm.body() instanceof ServerPlayer hunter) {
                Social.hold(hunter, null);
            }
        }
        show(false);
    }

    private Vec3 top() {
        return barrel.getCenter().add(0, 0.75, 0);
    }

    private void effort() {
        float strain = (float) Math.abs(bout.balance()) / Bout.FULL_TILT;
        sound(SoundEvents.WOOD_HIT, 0.5f, 0.6f + 0.3f * strain);
        for (Arm arm : new Arm[] {first, second}) {
            particles(ParticleTypes.SPLASH, arm.body().getEyePosition().add(0, 0.1, 0), 3, 0.15, 0);
        }
        particles(ParticleTypes.CRIT, top(), 2, 0.1, 0.05);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, barrel, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private void particles(ParticleOptions kind, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(kind, at.x, at.y, at.z, count, spread, spread / 2, spread, speed);
    }

    /** To the two of them wherever they are now, and to whoever is around. */
    private void announce(Component result) {
        Vec3 middle = barrel.getCenter();
        for (var player : level.getServer().getPlayerList().getPlayers()) {
            if (has(player) || player.level() == level && player.position().closerThan(middle, RESULT_FROM)) {
                player.displayClientMessage(result, true);
            }
        }
    }

    private void show(boolean held) {
        var message = new BoutShown(barrel, first.body().getId(), second.body().getId(), facing, bout.phase(), bout.balance(), bout.left(), held);
        Vec3 middle = barrel.getCenter();
        PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, SEEN_FROM, message);
    }
}
