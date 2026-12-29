package dev.wyverncraft.combat;

import dev.wyverncraft.api.Noise;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.api.WeaponFamily;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.beast.Woundable;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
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
        WeaponFamilies.of(Equipment.weapon(player)).swing(state.move()).forEach(noise -> play(player, player.position(), noise, state.charge()));
    }

    static void impact(ServerPlayer player, Vec3 where, WeaponFamily family, CombatState state) {
        family.impact(state.move()).forEach(noise -> play(player, where, noise, state.charge()));
        player.serverLevel().sendParticles(ParticleTypes.CRIT, where.x, where.y, where.z,
                5 + 5 * state.charge(), 0.2, 0.2, 0.2, 0.3);
    }

    /** Dust and pieces of the ground, in a ring. */
    static void shock(ServerPlayer player, Vec3 centre, double reach) {
        var ground = player.serverLevel().getBlockState(BlockPos.containing(centre.x, centre.y - 0.5, centre.z));
        if (!ground.isAir()) {
            player.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), centre.x, centre.y + 0.1, centre.z,
                    (int) (20 * reach), reach / 2, 0.1, reach / 2, 0.2);
        }
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, centre.x, centre.y + 0.2, centre.z, (int) (6 * reach), reach / 3, 0.05, reach / 3, 0.08);
        player.serverLevel().playSound(null, centre.x, centre.y, centre.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1, 0.8f);
    }

    /** A focus attack takes hold of a wound. */
    static void seized(ServerPlayer player, AABB wound) {
        Vec3 where = wound.getCenter();
        player.serverLevel().playSound(null, where.x, where.y, where.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.2f, 0.6f);
        Woundable.bleed(player.serverLevel(), wound, 15);
    }

    /** The blade goes through the wound that the attack holds, before the last blow. */
    static void cut(ServerPlayer player, AABB wound, Vec3 where) {
        player.serverLevel().playSound(null, where.x, where.y, where.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.6f, 0.7f);
        Woundable.bleed(player.serverLevel(), wound, 10);
    }

    /** The wound bursts under the last blow. */
    static void burst(ServerPlayer player, Vec3 where) {
        var level = player.serverLevel();
        level.sendParticles(ParticleTypes.EXPLOSION, where.x, where.y, where.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, where.x, where.y, where.z, 60, 0.4, 0.4, 0.4, 0.9);
        level.playSound(null, where.x, where.y, where.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.4f, 0.7f);
        level.playSound(null, where.x, where.y, where.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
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

    private static void play(ServerPlayer player, Vec3 where, Noise noise, int charge) {
        player.serverLevel().playSound(null, where.x, where.y, where.z, noise.sound().value(), SoundSource.PLAYERS,
                noise.volume() + noise.volumePerCharge() * charge, noise.pitch() + noise.pitchPerCharge() * charge);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                sound, SoundSource.PLAYERS, volume, pitch);
    }
}
