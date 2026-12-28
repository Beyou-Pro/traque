package dev.wyverncraft.client;

import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Critical;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** What the levels of a skill do, in words. Everything is read from the values, so a data pack never needs to describe its own. */
public final class SkillText {
    private static final int TICKS_PER_SECOND = 20;

    /** With nothing more than these, only the mark lasts: the time means nothing to the player. */
    private static final Set<SkillParameter> AT_ONCE = EnumSet.of(SkillParameter.STAMINA_BACK, SkillParameter.SECONDS, SkillParameter.RECHARGE);

    private SkillText() {}

    /** A picture of 9 by 9. A skill of a data pack without one gets the usual sign of what is missing. */
    public static ResourceLocation icon(String skill) {
        return ResourceLocation.parse(skill).withPath(path -> "textures/gui/skill/" + path + ".png");
    }

    /** One line for each condition: "Full health: raw +6". */
    public static Map<Condition, Component> lines(Map<Condition, Map<SkillParameter, Float>> level) {
        Map<Condition, Component> lines = new EnumMap<>(Condition.class);
        level.forEach((condition, changes) -> {
            MutableComponent all = Component.empty();
            // How often the stamina comes back is said right after it.
            var shown = new LinkedHashMap<SkillParameter, Float>();
            for (var first : new SkillParameter[] {SkillParameter.STAMINA_BACK, SkillParameter.RECHARGE}) {
                if (changes.containsKey(first)) {
                    shown.put(first, changes.get(first));
                }
            }
            shown.putAll(new EnumMap<>(changes));
            if (AT_ONCE.containsAll(changes.keySet())) {
                shown.remove(SkillParameter.SECONDS);
            }
            shown.forEach((parameter, value) -> all.append(all.getSiblings().isEmpty() ? "" : ", ")
                    .append(Component.translatable("skill_effect.wyverncraft." + Names.of(parameter), value(parameter, value))));
            lines.put(condition, condition == Condition.ALWAYS ? all
                    : Component.translatable("skills.wyverncraft.under", Component.translatable("condition.wyverncraft." + Names.of(condition)), all));
        });
        return lines;
    }

    static Component value(SkillParameter parameter, float value) {
        return switch (parameter) {
            case CRITICAL -> Component.literal("x" + number(Critical.CRITICAL.physical(value)));
            case CRITICAL_ELEMENT -> Component.literal("x" + number(Critical.CRITICAL.elemental(value)));
            case AFFINITY -> percent(signed(value));
            case EDGE_KEPT, SOFTENING, LEFTOVERS -> percent(number(value));
            case GUARD_UP -> percent(signed(-100 * value));
            case SHARPENING_SAVED, RISE_SAVED -> seconds(signed(-value / TICKS_PER_SECOND));
            case ROLL_SAFE -> seconds(signed(value / TICKS_PER_SECOND));
            case SECONDS, RECHARGE -> seconds(number(value));
            default -> parameter.isFactor() ? percent(signed(100 * (value - 1))) : Component.literal(signed(value));
        };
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
