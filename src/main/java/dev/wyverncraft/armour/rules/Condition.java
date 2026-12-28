package dev.wyverncraft.armour.rules;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * When a part of a skill works. Another mod adds its own with {@link #timed} and says when it begins with {@code Skills.begin}: it then
 * lasts as long as the skills that wait for it say, and shows under the bars of the hunter.
 */
@AddonApi
public final class Condition extends Named<Condition> {
    /** By name. The mods are built at the same time, so more than one may add to it. */
    private static final Map<String, Condition> ALL = new ConcurrentHashMap<>();

    public static final Condition ALWAYS = own("always");

    // What the hunter is now
    public static final Condition FULL_HEALTH = own("full_health"), LOW_HEALTH = own("low_health");
    /** Some health is still to come back by itself. */
    public static final Condition RED_HEALTH = own("red_health");

    // What the hunter did, see SkillTimers
    /** The stamina has been full for a while. */
    public static final Condition RESTED = own("rested");
    /** Some swings of the blade landed one after the other, but not enough for {@link #LONG_CHAIN}. */
    public static final Condition CHAIN = earned("chain"), LONG_CHAIN = earned("long_chain");
    /** After a perfect guard. */
    public static final Condition RIPOSTE = earned("riposte");
    /** After having been thrown to the ground. */
    public static final Condition COUNTER = earned("counter");
    /** After having sharpened the weapon. */
    public static final Condition POLISHED = earned("polished");
    /** After having rolled through a blow. */
    public static final Condition DODGE = earned("dodge");

    // What the blow is. Only the server knows
    /** The first attack after having drawn the weapon. */
    public static final Condition DRAW_ATTACK = own("draw_attack");
    /** On a part that lets much through. */
    public static final Condition WEAK_ZONE = own("weak_zone");
    /** The blade on a hard part. */
    public static final Condition HARD_ZONE = own("hard_zone");

    // The element of the weapon
    public static final Condition FIRE = own("fire"), WATER = own("water"), THUNDER = own("thunder"), ICE = own("ice"), VOID = own("void");

    /** Part of the health that is low, below this or equal to it. */
    public static final float LOW = 0.35f;
    /** Physical zone from which a part is weak for the skills. Not the one from which it is shown as weak. */
    private static final float WEAK_FROM = 45;

    private final boolean timed;

    private Condition(String id, boolean timed) {
        super(id, ALL);
        this.timed = timed;
    }

    private static Condition own(String name) {
        return own(name, false);
    }

    private static Condition earned(String name) {
        return own(name, true);
    }

    private static Condition own(String name, boolean timed) {
        var condition = new Condition(name, timed);
        ALL.put(name, condition);
        return condition;
    }

    /**
     * Something that a hunter did or met, and that ends by itself. To call while the mod is built, on both sides. Its words are the text
     * {@code condition.<namespace>.<name>}. In the file of a skill it needs its {@code seconds}.
     *
     * @param id with the namespace of the mod, like {@code "mymod:struck_by_lightning"}
     */
    public static Condition timed(String id) {
        return add(ALL, new Condition(id, true));
    }

    /** Null when nobody added it. */
    @Nullable
    public static Condition of(String id) {
        return ALL.get(id);
    }

    /** Ours in their order, that of the packets, then those of the other mods by name. */
    public static List<Condition> all() {
        return ALL.values().stream().sorted().toList();
    }

    /** Whether it ends by itself after the seconds that the skill gives. */
    public boolean isTimed() {
        return timed;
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
