package dev.wyverncraft.combat;

import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Sounds and particles of the attacks, sent by the server so that everyone around notices them. */
public final class SwingEffects {
    private SwingEffects() {}

    /** A chime that rises with each level, and a hiss when the charge fades. The glow is drawn by the clients. */
    static void charge(ServerPlayer player, int level, boolean fading) {
        if (fading) {
            sound(player, SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.7f);
            return;
        }
        switch (level) {
            case 1 -> sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 0.6f);
            case 2 -> sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.95f);
            default -> {
                sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
                sound(player, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.35f, 1.5f);
            }
        }
    }

    static void swing(ServerPlayer player, CombatState state) {
        switch (state.stance()) {
            case CLEAVING -> {
                sound(player, SoundEvents.ENDER_DRAGON_FLAP, 0.4f, 1.5f - 0.15f * state.charge() - 0.15f * state.combo());
                if (Swings.isMountainfall(state)) {
                    sound(player, SoundEvents.MACE_SMASH_AIR, 0.6f, 0.7f);
                }
            }
            case LEAPING -> sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.5f);
            case RISING -> sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.1f - 0.1f * state.charge());
            case TACKLING -> sound(player, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.9f, 0.7f);
            case KICKING -> sound(player, SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 0.8f);
            default -> sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f);
        }
    }

    static void impact(ServerPlayer player, Vec3 where, CombatState state) {
        if (state.stance() == Stance.TACKLING || state.stance() == Stance.KICKING) {
            soundAt(player, where, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, state.stance() == Stance.KICKING ? 1.1f : 0.7f);
        } else {
            soundAt(player, where, SoundEvents.PLAYER_ATTACK_CRIT, 0.7f + 0.1f * state.charge(), 0.9f - 0.12f * state.charge());
        }
        if (Swings.isMountainfall(state)) {
            soundAt(player, where, SoundEvents.MACE_SMASH_GROUND, 0.5f + 0.15f * state.charge(), 0.8f);
        }
        player.serverLevel().sendParticles(ParticleTypes.CRIT, where.x, where.y, where.z,
                5 + 5 * state.charge(), 0.2, 0.2, 0.2, 0.3);
    }

    /** A dull shock, or a clear ring over it when the guard is perfect. */
    static void guard(ServerPlayer player, boolean perfect) {
        sound(player, SoundEvents.SHIELD_BLOCK, 0.9f, perfect ? 1.2f : 0.7f);
        if (perfect) {
            sound(player, SoundEvents.BELL_BLOCK, 1, 1.7f);
        }
    }

    /** For the owner of the weapon only: its edge just got a level worse. */
    static void dulled(ServerPlayer player) {
        player.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8f, 1.5f);
    }

    /** A breath of wind and a small cloud: the roll went through the blow. */
    public static void dodged(ServerPlayer player) {
        sound(player, SoundEvents.BREEZE_SLIDE, 0.35f, 1.7f);
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.3, player.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
    }

    static void guardBroken(ServerPlayer player) {
        sound(player, SoundEvents.SHIELD_BREAK, 1, 0.7f);
    }

    static void thrown(ServerPlayer player) {
        sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 0.6f);
    }

    static void landed(ServerPlayer player) {
        sound(player, SoundEvents.PLAYER_BIG_FALL, 0.8f, 0.8f);
    }

    private static void soundAt(ServerPlayer player, Vec3 where, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, where.x, where.y, where.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                sound, SoundSource.PLAYERS, volume, pitch);
    }
}
