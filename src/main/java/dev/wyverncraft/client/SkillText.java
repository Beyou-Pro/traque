package dev.wyverncraft.client;

import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.damage.rules.Critical;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import static java.util.Map.entry;

/** What the levels of a skill do, in words. Everything is read from the values, so a data pack never needs to describe its own. */
public final class SkillText {
    private static final int TICKS_PER_SECOND = 20;

    /** With nothing more than these, only the mark lasts: the time means nothing to the player. */
    private static final Set<SkillParameter> AT_ONCE = Set.of(SkillParameter.STAMINA_BACK, SkillParameter.SECONDS, SkillParameter.RECHARGE);

    /** Those that are neither points nor a factor. */
    private static final Map<SkillParameter, Function<Float, Component>> UNITS = Map.ofEntries(
            entry(SkillParameter.CRITICAL, value -> Component.literal("x" + number(Critical.CRITICAL.physical(value)))),
            entry(SkillParameter.CRITICAL_ELEMENT, value -> Component.literal("x" + number(Critical.CRITICAL.elemental(value)))),
            entry(SkillParameter.AFFINITY, value -> percent(signed(value))),
            entry(SkillParameter.EDGE_KEPT, value -> percent(number(value))),
            entry(SkillParameter.SOFTENING, value -> percent(number(value))),
            entry(SkillParameter.LEFTOVERS, value -> percent(number(value))),
            entry(SkillParameter.GUARD_UP, value -> percent(signed(-100 * value))),
            entry(SkillParameter.SHARPENING_SAVED, value -> seconds(signed(-value / TICKS_PER_SECOND))),
            entry(SkillParameter.RISE_SAVED, value -> seconds(signed(-value / TICKS_PER_SECOND))),
            entry(SkillParameter.ROLL_SAFE, value -> seconds(signed(value / TICKS_PER_SECOND))),
            entry(SkillParameter.SECONDS, value -> seconds(number(value))),
            entry(SkillParameter.RECHARGE, value -> seconds(number(value))));

    private SkillText() {}

    /** A picture of 9 by 9. A skill of a data pack without one gets the usual sign of what is missing. */
    public static ResourceLocation icon(String skill) {
        return ResourceLocation.parse(skill).withPath(path -> "textures/gui/skill/" + path + ".png");
    }

    /** One line for each condition: "Full health: raw +6". */
    public static Map<Condition, Component> lines(Map<Condition, Map<SkillParameter, Float>> level) {
        Map<Condition, Component> lines = new TreeMap<>();
        level.forEach((condition, changes) -> {
            MutableComponent all = Component.empty();
            // How often the stamina comes back is said right after it.
            var shown = new LinkedHashMap<SkillParameter, Float>();
            for (var first : new SkillParameter[] {SkillParameter.STAMINA_BACK, SkillParameter.RECHARGE}) {
                if (changes.containsKey(first)) {
                    shown.put(first, changes.get(first));
                }
            }
            shown.putAll(new TreeMap<>(changes));
            if (AT_ONCE.containsAll(changes.keySet())) {
                shown.remove(SkillParameter.SECONDS);
            }
            shown.forEach((parameter, value) -> all.append(all.getSiblings().isEmpty() ? "" : ", ")
                    .append(Component.translatable(parameter.textKey("skill_effect"), value(parameter, value))));
            lines.put(condition, condition == Condition.ALWAYS ? all
                    : Component.translatable("skills.wyverncraft.under", Component.translatable(condition.textKey("condition")), all));
        });
        return lines;
    }

    static Component value(SkillParameter parameter, float value) {
        return UNITS.getOrDefault(parameter, parameter.isFactor() ? factor -> percent(signed(100 * (factor - 1))) : points -> Component.literal(signed(points)))
                .apply(value);
    }

    private static Component percent(String number) {
        return Component.translatable("skills.wyverncraft.percent", number);
    }

    private static Component seconds(String number) {
        return Component.translatable("skills.wyverncraft.seconds", number);
    }

    private static String signed(float value) {
        return (value > 0 ? "+" : "") + number(value);
    }

    /** With two decimals at most. */
    private static String number(float value) {
        return new BigDecimal(value).setScale(Math.abs(value) < 10 ? 2 : 0, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
