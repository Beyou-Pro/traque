package dev.wyverncraft.armour;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** A piece that shows on the body. Its worth is in its component, its slot in its tag. */
public final class ArmourItem extends Item {
    /** Texture of the whole set, on the shape that all sets share. */
    public final ResourceLocation texture;

    public ArmourItem(Properties properties, ResourceLocation texture) {
        super(properties);
        this.texture = texture;
    }
}
