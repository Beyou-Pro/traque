package dev.wyverncraft.harm;

import dev.wyverncraft.harm.rules.HarmProfile;

/** A {@link net.minecraft.world.damagesource.DamageSource} that knows better than its damage type what it does. */
public interface HarmSource {
    HarmProfile harm();
}
