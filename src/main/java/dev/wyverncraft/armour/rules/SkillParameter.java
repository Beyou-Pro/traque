package dev.wyverncraft.armour.rules;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.damage.rules.Element;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the levels of a skill change. A data pack gives the values, the code that needs one reads the {@link Worn#value total}. Another mod adds
 * its own with {@link #sum} or {@link #factor}: the files of the skills, the tooltips and the list of the skills know it from then on, and that mod
 * does what it says.
 */
@AddonApi
public final class SkillParameter extends Named<SkillParameter> {
    /** By name. The mods are built at the same time, so more than one may add to it. */
    private static final Map<String, SkillParameter> ALL = new ConcurrentHashMap<>();

    /** Points of raw strength, added after {@link #RAW_FACTOR}. */
    public static final SkillParameter RAW = own("raw", 0, 1000, Total.SUM);
    public static final SkillParameter RAW_FACTOR = own("raw_factor", 0, 10, Total.PRODUCT);
    /** Factor of all the raw strength, once every point is added. */
    public static final SkillParameter POWER = own("power", 0, 10, Total.PRODUCT);
    /** In percent, added to that of the weapon. */
    public static final SkillParameter AFFINITY = own("affinity", -100, 100, Total.SUM);
    /** Added to what a critical hit multiplies: 0.1 makes it 1.35 instead of 1.25. */
    public static final SkillParameter CRITICAL = own("critical", 0, 5, Total.SUM);
    /** The same for the damage of the element, that a critical hit leaves as it is without this. */
    public static final SkillParameter CRITICAL_ELEMENT = own("critical_element", 0, 5, Total.SUM);
    /** Points as they are shown, only for a weapon that has an element, after {@link #ELEMENT_FACTOR}. */
    public static final SkillParameter ELEMENT = own("element", 0, 1000, Total.SUM);
    public static final SkillParameter ELEMENT_FACTOR = own("element_factor", 0, 10, Total.PRODUCT);
    /** Factor of the damage that counts to break a part. The creature does not suffer more. */
    public static final SkillParameter BREAKING = own("breaking", 0, 10, Total.PRODUCT);

    /** Chance in percent that a swing takes nothing from the edge. */
    public static final SkillParameter EDGE_KEPT = own("edge_kept", 0, 100, Total.SUM);
    /** Points of the edge that only appear with this, above the best of the others. */
    public static final SkillParameter EDGE_POINTS = own("edge_points", 0, 1000, Total.SUM);
    /** Ticks that sharpening no longer takes. */
    public static final SkillParameter SHARPENING_SAVED = own("sharpening_saved", 0, 40, Total.SUM);

    /** Factor of the time that each level of a charge takes. */
    public static final SkillParameter CHARGE_TIME = own("charge_time", 0.1f, 10, Total.PRODUCT);
    public static final SkillParameter SHEATHE_SPEED = own("sheathe_speed", 0.1f, 10, Total.PRODUCT);
    /** Ticks that a hunter no longer spends on the ground. */
    public static final SkillParameter RISE_SAVED = own("rise_saved", 0, 28, Total.SUM);
    public static final SkillParameter ROLL_DISTANCE = own("roll_distance", 0, 3, Total.PRODUCT);
    /** Ticks added to those where nothing touches a rolling hunter. */
    public static final SkillParameter ROLL_SAFE = own("roll_safe", 0, 5, Total.SUM);
    /** Factor of the price of an action that is paid at once, like the roll. */
    public static final SkillParameter FIXED_COST = own("fixed_cost", 0, 10, Total.PRODUCT);
    /** Factor of what comes back each tick. The pause before it stays the same. */
    public static final SkillParameter STAMINA_REFILL = own("stamina_refill", 0, 10, Total.PRODUCT);
    /** Factor of the pace at which hunting wears the stamina, 0 to stop it. */
    public static final SkillParameter HUNT_WEAR = own("hunt_wear", 0, 10, Total.PRODUCT);
    /** Stamina that comes back at once. */
    public static final SkillParameter STAMINA_BACK = own("stamina_back", 0, 100, Total.SUM);

    /** Points added to both thresholds of the weapon, see {@link dev.wyverncraft.combat.rules.GuardStrength}. */
    public static final SkillParameter GUARD = own("guard", 0, 1000, Total.SUM);
    public static final SkillParameter GUARD_COST = own("guard_cost", 0, 10, Total.PRODUCT);
    /** Factor of what still goes through the guard. */
    public static final SkillParameter GUARD_THROUGH = own("guard_through", 0, 1, Total.PRODUCT);
    /** Part that the guard stops of the blows made to ignore it. */
    public static final SkillParameter GUARD_UP = own("guard_up", 0, 1, Total.SUM);
    /** Factor of what goes through the shoulder. */
    public static final SkillParameter SHOULDER_THROUGH = own("shoulder_through", 0, 1, Total.PRODUCT);
    /** Factor of the push of ordinary blows. */
    public static final SkillParameter PUSH = own("push", 0, 1, Total.PRODUCT);

    /** Points added after {@link #DEFENCE_FACTOR}. */
    public static final SkillParameter DEFENCE = own("defence", 0, 1000, Total.SUM);
    /** Factor of the defence of the pieces. */
    public static final SkillParameter DEFENCE_FACTOR = own("defence_factor", 0, 10, Total.PRODUCT);
    /** Part that is kept of all that the skills add to the defence. */
    public static final SkillParameter DEFENCE_KEPT = own("defence_kept", 0, 1, Total.PRODUCT);
    public static final SkillParameter RESISTANCE = own("resistance", -100, 100, Total.SUM);
    public static final SkillParameter FIRE_RESISTANCE = own("fire_resistance", -100, 100, Total.SUM);
    public static final SkillParameter WATER_RESISTANCE = own("water_resistance", -100, 100, Total.SUM);
    public static final SkillParameter THUNDER_RESISTANCE = own("thunder_resistance", -100, 100, Total.SUM);
    public static final SkillParameter ICE_RESISTANCE = own("ice_resistance", -100, 100, Total.SUM);
    public static final SkillParameter VOID_RESISTANCE = own("void_resistance", -100, 100, Total.SUM);
    /** Chance in percent that a blow is softened by {@link #SOFTENED}. */
    public static final SkillParameter SOFTENING = own("softening", 0, 100, Total.SUM);
    public static final SkillParameter SOFTENED = own("softened", 0, 1, Total.PRODUCT);

    /** Factor of all the care received, but not of the red health. */
    public static final SkillParameter HEALING = own("healing", 0, 10, Total.PRODUCT);
    /** Factor of what the red health gives back each second. */
    public static final SkillParameter RED_HEALING = own("red_healing", 0, 100, Total.PRODUCT);
    /** Factor of how long poison lasts, 0 to never have it. */
    public static final SkillParameter POISON_TIME = own("poison_time", 0, 1, Total.PRODUCT);
    /** Factor of how long the good effects of what is eaten or drunk last. */
    public static final SkillParameter EFFECT_TIME = own("effect_time", 0, 10, Total.PRODUCT);
    /** Factor of the time it takes to eat or to drink. */
    public static final SkillParameter EATING_TIME = own("eating_time", 0.1f, 10, Total.PRODUCT);
    /** Chance in percent to keep what was eaten or drunk. */
    public static final SkillParameter LEFTOVERS = own("leftovers", 0, 100, Total.SUM);

    /** How long the {@link Condition} it is written under lasts. */
    public static final SkillParameter SECONDS = own("seconds", 0, 3600, Total.HIGHEST);
    /** Seconds before it can be earned again. */
    public static final SkillParameter RECHARGE = own("recharge", 0, 3600, Total.HIGHEST);

    /** How the values of several skills make one. */
    private enum Total { SUM, PRODUCT, HIGHEST }

    /** Bounds of what one level may say. */
    public final float least, most;
    private final Total total;

    private SkillParameter(String id, float least, float most, Total total) {
        super(id, ALL);
        this.least = least;
        this.most = most;
        this.total = total;
    }

    private static SkillParameter own(String name, float least, float most, Total total) {
        var parameter = new SkillParameter(name, least, most, total);
        ALL.put(name, parameter);
        return parameter;
    }

    /**
     * Points that add up, 0 without any skill. To call while the mod is built, on both sides: a file that names it is refused before. Its words are the
     * text {@code skill_effect.<namespace>.<name>}, where {@code %s} is the value with its sign.
     *
     * @param id    with the namespace of the mod, like {@code "mymod:sparks"}
     * @param least what one level may give, at least
     */
    public static SkillParameter sum(String id, float least, float most) {
        return add(ALL, new SkillParameter(id, least, most, Total.SUM));
    }

    /** The same for what multiplies something, 1 without any skill. Shown in percent: 0.9 is -10 %. */
    public static SkillParameter factor(String id, float least, float most) {
        return add(ALL, new SkillParameter(id, least, most, Total.PRODUCT));
    }

    /** Null when nobody added it. */
    @Nullable
    public static SkillParameter of(String id) {
        return ALL.get(id);
    }

    /** Ours in their order, then those of the other mods by name. */
    public static List<SkillParameter> all() {
        return ALL.values().stream().sorted().toList();
    }

    /** Whether it multiplies something. */
    public boolean isFactor() {
        return total == Total.PRODUCT;
    }

    /** The value without any skill. */
    public float neutral() {
        return isFactor() ? 1 : 0;
    }

    float combine(float one, float other) {
        return switch (total) {
            case SUM -> one + other;
            case PRODUCT -> one * other;
            case HIGHEST -> Math.max(one, other);
        };
    }

    static SkillParameter resistance(Element element) {
        return switch (element) {
            case FIRE -> FIRE_RESISTANCE;
            case WATER -> WATER_RESISTANCE;
            case THUNDER -> THUNDER_RESISTANCE;
            case ICE -> ICE_RESISTANCE;
            case VOID -> VOID_RESISTANCE;
        };
    }
}
