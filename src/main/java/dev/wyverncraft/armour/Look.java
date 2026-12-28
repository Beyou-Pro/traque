package dev.wyverncraft.armour;

import dev.wyverncraft.api.AddonApi;
import net.minecraft.resources.ResourceLocation;

/**
 * How a set looks when it is worn. Its bones are {@code helmet_head}, {@code chest_body}, {@code chest_right_arm}, {@code chest_left_arm},
 * {@code belt_body}, {@code leggings_right_leg}, {@code leggings_left_leg}, {@code boots_right_leg} and {@code boots_left_leg}, each one placed like that part
 * of the body of a player. Others may hang on them, see {@code ArmourModel} for those that move.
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
