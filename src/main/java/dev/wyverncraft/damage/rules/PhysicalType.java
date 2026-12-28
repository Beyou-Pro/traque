package dev.wyverncraft.damage.rules;

import dev.wyverncraft.api.AddonApi;

/** How a blow hurts. A body part can resist one and not the other. */
@AddonApi
public enum PhysicalType {
    SEVERING, CRUSHING, PIERCING
}
