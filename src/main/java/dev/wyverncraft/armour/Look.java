package dev.wyverncraft.armour;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.resources.ResourceLocation;

/**
 * How a set looks when it is worn.
 *
 * @param geometry its boxes, in {@code assets/wyverncraft/geometry}
 */
public record Look(String geometry, ResourceLocation texture) {
    public static Look of(String geometry, String set) {
        return new Look(geometry, Wyverncraft.id("textures/entity/armour/" + set + ".png"));
    }
}
