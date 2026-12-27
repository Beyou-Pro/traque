package dev.wyverncraft.combat;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.world.item.ItemStack;

/**
 * One attack, or one guard, of a player.
 *
 * @param yaw     direction of the body, locked for the whole swing
 * @param touched ids of the entities this swing already reached; only the server fills it
 * @param blockedAt while guarding, tick of the last blow the guard paid for; only the server fills it
 * @param blocked   strength of that blow, 0 before the first one
 * @param weapon    the one that hit during this swing, or an empty stack; only the server fills it
 * @param worn      points of its edge that this swing already cost
 */
public record Swing(float yaw, IntSet touched, int blockedAt, float blocked, ItemStack weapon, int worn) {
    public Swing(float yaw) {
        this(yaw, new IntOpenHashSet(), 0, 0, ItemStack.EMPTY, 0);
    }

    Swing withBlock(int ticks, float damage) {
        return new Swing(yaw, touched, ticks, damage, weapon, worn);
    }

    Swing withWear(ItemStack weapon, int worn) {
        return new Swing(yaw, touched, blockedAt, blocked, weapon, worn);
    }
}
