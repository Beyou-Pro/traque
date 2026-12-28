package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;

/** When a part of a skill works. */
public enum Condition {
    ALWAYS,

    // What the hunter is now
    FULL_HEALTH, LOW_HEALTH,
    /** Some health is still to come back by itself. */
    RED_HEALTH,

    // What the hunter did, see SkillTimers
    /** The stamina has been full for a while. */
    RESTED,
    /** Some swings of the blade landed one after the other, but not enough for {@link #LONG_CHAIN}. */
    CHAIN, LONG_CHAIN,
    /** After a perfect guard. */
    RIPOSTE,
    /** After having been thrown to the ground. */
    COUNTER,
    /** After having sharpened the weapon. */
    POLISHED,
    /** After having rolled through a blow. */
    DODGE,

    // What the blow is. Only the server knows
    /** The first attack after having drawn the weapon. */
    DRAW_ATTACK,
    /** On a part that lets much through. */
    WEAK_ZONE,
    /** The blade on a hard part. */
    HARD_ZONE,

    // The element of the weapon
    FIRE, WATER, THUNDER, ICE, VOID;

    /** Part of the health that is low, below this or equal to it. */
    public static final float LOW = 0.35f;
    /** Physical zone from which a part is weak for the skills. Not the one from which it is shown as weak. */
    private static final float WEAK_FROM = 45;

    /** Whether it ends by itself after the seconds that the skill gives. */
    public boolean isTimed() {
        return this == CHAIN || this == LONG_CHAIN || this == RIPOSTE || this == COUNTER || this == POLISHED || this == DODGE;
    }

    /** Whether it comes from {@link SkillTimers}. */
    public boolean isEarned() {
        return this == RESTED || isTimed();
    }

    /**
     * What the part that is struck makes true, or {@link #ALWAYS} when it changes nothing.
     *
     * @param zone physical zone of the part, from 0 to 100
     */
    public static Condition of(float zone, boolean blade) {
        return zone >= WEAK_FROM ? WEAK_ZONE : zone < HitZones.HARD_BELOW && blade ? HARD_ZONE : ALWAYS;
    }

    public static Condition of(Element element) {
        return switch (element) {
            case FIRE -> FIRE;
            case WATER -> WATER;
            case THUNDER -> THUNDER;
            case ICE -> ICE;
            case VOID -> VOID;
        };
    }
}
