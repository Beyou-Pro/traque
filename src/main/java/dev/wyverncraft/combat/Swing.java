package dev.wyverncraft.combat;

import dev.wyverncraft.combat.rules.GuardReaction;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * One attack, or one guard, of a player.
 *
 * @param yaw     direction of the body, locked for the whole swing
 * @param touched ids of the entities this swing already reached; only the server fills it
 * @param blockedAt while guarding, tick of the last blow the guard paid for; only the server fills it
 * @param blocked   how hard that blow pushed the guard, null before the first one
 * @param weapon    the one that hit during this swing, or an empty stack; only the server fills it
 * @param worn      points of its edge that this swing already cost
 * @param spared    whether a skill keeps this swing from costing any, decided once by its first blow
 */
public record Swing(float yaw, IntSet touched, int blockedAt, @Nullable GuardReaction blocked, ItemStack weapon, int worn, boolean spared) {
    public Swing(float yaw) {
        this(yaw, new IntOpenHashSet(), 0, null, ItemStack.EMPTY, 0, false);
    }

    Swing withBlock(int ticks, GuardReaction reaction) {
        return new Swing(yaw, touched, ticks, reaction, weapon, worn, spared);
    }

    Swing withWear(ItemStack weapon, int worn, boolean spared) {
        return new Swing(yaw, touched, blockedAt, blocked, weapon, worn, spared);
    }
}
