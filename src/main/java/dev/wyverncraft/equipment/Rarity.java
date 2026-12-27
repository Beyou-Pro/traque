package dev.wyverncraft.equipment;

import com.mojang.serialization.Codec;
import dev.wyverncraft.armour.Armour;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * How far along the Forge a weapon, a piece of armour or a talisman is, from R1 to R12. It belongs to the model of the item: it is never drawn by
 * chance, closes nothing to anybody, and reinforcing does not change it. The only place that knows the colours.
 */
public final class Rarity {
    /** Red, green and blue, from R1 on. */
    private static final int[] COLORS = {0x969696, 0xDEDEDE, 0xA4C43B, 0x47A33F, 0x5CAEBB, 0x575FD9, 0x9272E3, 0xC76D46, 0xB3436A, 0x0AD5FA, 0xFAC81E, 0xB4F5FF};
    public static final int HIGHEST = COLORS.length;

    public static final Codec<Integer> CODEC = Codec.intRange(1, HIGHEST);

    private Rarity() {}

    /** 0 for what has none, such as a jewel or an item of the game. */
    public static int of(ItemStack stack) {
        return stack.getOrDefault(Armour.RARITY.get(), 0);
    }

    /** Without opacity. */
    public static int color(int rarity) {
        return COLORS[Math.clamp(rarity, 1, HIGHEST) - 1];
    }

    /** "R3", in its colour. */
    public static MutableComponent label(int rarity) {
        return Component.literal("R" + rarity).withColor(color(rarity));
    }
}
