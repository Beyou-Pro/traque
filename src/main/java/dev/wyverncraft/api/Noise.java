package dev.wyverncraft.api;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** One sound of an attack, for everyone around. A charge can change it, level by level. */
public record Noise(Holder<SoundEvent> sound, float volume, float pitch, float volumePerCharge, float pitchPerCharge) {
    public static Noise of(SoundEvent sound, float volume, float pitch) {
        return of(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), volume, pitch);
    }

    /** For a sound that another mod registers, maybe later. */
    public static Noise of(Holder<SoundEvent> sound, float volume, float pitch) {
        return new Noise(sound, volume, pitch, 0, 0);
    }

    /** What each level of the charge adds. */
    public Noise perCharge(float volume, float pitch) {
        return new Noise(sound, this.volume, this.pitch, volume, pitch);
    }
}
