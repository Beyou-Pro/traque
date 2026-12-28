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
 * @param heads   ids of those whose head it already reached; only the server fills it
 * @param blockedAt while guarding, tick of the last blow the guard paid for; only the server fills it
 * @param blocked   how hard that blow pushed the guard, null before the first one
 * @param weapon    the one that hit during this swing, or an empty stack; only the server fills it
 * @param worn      points of its edge that this swing already cost
 * @param spared    whether a skill keeps this swing from costing any, decided once by its first blow
 * @param aim       the part this swing goes to, or {@link Aim#NONE}
 * @param passed    id of another part of the same creature that the blade already met on its way to that one, or 0; only the server fills it
 */
public record Swing(float yaw, IntSet touched, IntSet heads, int blockedAt, @Nullable GuardReaction blocked, ItemStack weapon, int worn, boolean spared,
                    Aim aim, int passed) {
    public Swing(float yaw) {
        this(yaw, Aim.NONE);
    }

    Swing(float yaw, Aim aim) {
        this(yaw, new IntOpenHashSet(), new IntOpenHashSet(), 0, null, ItemStack.EMPTY, 0, false, aim, 0);
    }

    Swing withYaw(float yaw) {
        return new Swing(yaw, touched, heads, blockedAt, blocked, weapon, worn, spared, aim, passed);
    }

    /** Another round of the same swing: it can hurt the same ones again. */
    void again() {
        touched.clear();
        heads.clear();
    }

    Swing withPassed(int part) {
        return new Swing(yaw, touched, heads, blockedAt, blocked, weapon, worn, spared, aim, part);
    }

    Swing withBlock(int ticks, GuardReaction reaction) {
        return new Swing(yaw, touched, heads, ticks, reaction, weapon, worn, spared, aim, passed);
    }

    Swing withWear(ItemStack weapon, int worn, boolean spared) {
        return new Swing(yaw, touched, heads, blockedAt, blocked, weapon, worn, spared, aim, passed);
    }
}
