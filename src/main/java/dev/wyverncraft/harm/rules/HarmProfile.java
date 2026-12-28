package dev.wyverncraft.harm.rules;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.damage.rules.Element;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * What a source of damage does to a player: what it is made of, and what the guard can do about it.
 *
 * @param scale          health taken by one point of damage. {@link #VANILLA_SCALE} for whatever counts in the 20 health of the game.
 * @param elements       share of each element, from 0 to 1
 * @param fixed          share that neither defence nor resistances reduce. The rest of the blow is physical.
 * @param fixedBlockable whether the guard also reduces the fixed share
 * @param impact         how hard it pushes the guard back, whatever the damage, see {@link dev.wyverncraft.combat.rules.GuardStrength}
 * @param firm           even a perfect guard is pushed back by a medium reaction
 * @param recoverable    part of the loss becomes red health
 */
@AddonApi
public record HarmProfile(float scale, Map<Element, Float> elements, float fixed, boolean fixedBlockable, Blocking blocking,
                          float impact, boolean firm, boolean recoverable) {
    /** Players have 100 health instead of 20. */
    public static final float VANILLA_SCALE = 5;

    public enum Blocking {
        /** Any raised guard. */
        ORDINARY,
        /** Only a guard with the skill for it. It goes through any other as a whole. */
        GUARD_UP,
        NONE
    }

    /** For a source that nothing describes. */
    public static final HarmProfile UNKNOWN = new HarmProfile(VANILLA_SCALE, Map.of(), 0, false, Blocking.NONE, 0, false, false);

    public HarmProfile {
        elements = elements.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(elements));
    }

    /** One of our own attacks: physical, on the scale of the players, and made to be guarded. */
    public static HarmProfile blow(float impact) {
        return new HarmProfile(1, Map.of(), 0, false, Blocking.ORDINARY, impact, false, true);
    }

    /** The same with this share made of an element, next to those it already has. */
    public HarmProfile with(Element element, float share) {
        Map<Element, Float> all = new HashMap<>(elements);
        all.put(element, share);
        return new HarmProfile(scale, all, fixed, fixedBlockable, blocking, impact, firm, recoverable);
    }

    public HarmProfile scaled(float scale) {
        return new HarmProfile(scale, elements, fixed, fixedBlockable, blocking, impact, firm, recoverable);
    }

    /** Share of the blow that meets the defence. */
    public float physical() {
        float rest = 1 - fixed;
        for (float share : elements.values()) {
            rest -= share;
        }
        return Math.max(0, rest);
    }
}
