package dev.wyverncraft.armour;

import dev.wyverncraft.api.AddonApi;
import net.minecraft.resources.ResourceLocation;

/**
 * How a set looks when it is worn.
 *
 * @param geometry its boxes, in {@code assets/<namespace>/geometry/<path>.json} of the mod that has this namespace
 * @param texture  the whole path, with {@code textures/} and {@code .png}
 */
@AddonApi
public record Look(ResourceLocation geometry, ResourceLocation texture) {
    /** The usual places: {@code geometry/armour/<set>.json} and {@code textures/entity/armour/<set>.png}. */
    public static Look of(ResourceLocation set) {
        return new Look(set.withPrefix("armour/"), set.withPath(name -> "textures/entity/armour/" + name + ".png"));
    }
}
