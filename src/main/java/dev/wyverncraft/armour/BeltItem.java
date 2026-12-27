package dev.wyverncraft.armour;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** The game has no slot for belts: this one goes in ours, and we draw it. */
public final class BeltItem extends Item {
    /** Of the whole set. */
    public final ResourceLocation texture;

    public BeltItem(ResourceLocation texture, Properties properties) {
        super(properties);
        this.texture = texture;
    }
}
