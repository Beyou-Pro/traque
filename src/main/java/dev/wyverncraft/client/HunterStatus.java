package dev.wyverncraft.client;

import dev.wyverncraft.damage.ElementColors;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.HitSeries;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** What the hunter is worth, all equipment added up, and what other equipment would change. */
public final class HunterStatus {
    private static final Component NOTHING = Component.literal("-");

    private HunterStatus() {}

    /** Those that change come first. The same player twice: only what they are now. */
    public static List<PanelLine> skills(Player now, Player then) {
        Worn before = Armour.worn(now), after = Armour.worn(then);
        var known = Armour.catalogue(now.registryAccess());
        var ids = new TreeSet<>(before.skills().keySet());
        ids.addAll(after.skills().keySet());
        List<PanelLine.Level> levels = new ArrayList<>();
        for (String id : ids) {
            var skill = known.skill(id);
            var help = new ArrayList<Component>();
            help.add(Armour.skillName(id).withColor(Panel.HEADING));
            help.addAll(SkillText.lines(skill.level(after.level(id) > 0 ? after.level(id) : before.level(id))).values());
            levels.add(new PanelLine.Level(id, Armour.skillName(id), before.level(id), after.level(id), skill.maxLevel(), help));
        }
        levels.sort(Comparator.comparing((PanelLine.Level level) -> level.before() == level.after()).thenComparing(level -> level.name().getString()));
        return List.copyOf(levels);
    }

    /** The longest health and stamina can be now. */
    static List<PanelLine> vitals(Player player) {
        List<PanelLine> lines = new ArrayList<>();
        float health = Mth.ceil(player.getMaxHealth()), stamina = Combat.get(player).stamina().nominal();
        number(lines, "health", health, health, "");
        number(lines, "stamina", stamina, stamina, "");
        return lines;
    }

    public static List<PanelLine> status(Player now, Player then) {
        List<PanelLine> lines = new ArrayList<>();
        // The same moment for both: only the equipment differs.
        Set<Condition> active = Skills.now(now);
        Worn before = Armour.worn(now), after = Armour.worn(then);
        ItemStack held = Equipment.weapon(now), tried = Equipment.weapon(then);
        if (!held.isEmpty() || !tried.isEmpty()) {
            WeaponStats old = held.isEmpty() ? null : before.strengthen(Weapons.stats(held), active), other = tried.isEmpty() ? null : after.strengthen(Weapons.stats(tried), active);
            heading(lines, "attack");
            number(lines, "raw", old == null ? 0 : old.raw(), other == null ? 0 : other.raw(), "");
            number(lines, "affinity", old == null ? 0 : old.affinity(), other == null ? 0 : other.affinity(), " %");
            element(lines, old, other);
            lines.add(new PanelLine.Value(name("sharpness"), edge(now), edge(then), Integer.compare(edgeLevel(then), edgeLevel(now))));
        }
        heading(lines, "defence");
        float defence = before.defence(active), more = after.defence(active);
        number(lines, "defence", defence, more, "");
        lines.add(new PanelLine.Value(name("damage"), damage(defence), damage(more), Float.compare(more, defence)));
        heading(lines, "resistances");
        for (Element element : Element.values()) {
            float one = before.resistance(element), two = after.resistance(element);
            lines.add(new PanelLine.Value(Names.text(element).withColor(ElementColors.of(element)), plain(one), plain(two), Float.compare(two, one)));
        }
        return lines;
    }

    private static void heading(List<PanelLine> lines, String key) {
        var text = Component.translatable("forge.wyverncraft.heading." + key).getVisualOrderText();
        lines.add(new PanelLine.Text(ItemStack.EMPTY, List.of(text), 2, Panel.HEADING, false, null));
    }

    private static Component name(String key) {
        return Component.translatable("forge.wyverncraft.status." + key);
    }

    private static void number(List<PanelLine> lines, String key, float before, float after, String unit) {
        lines.add(new PanelLine.Value(name(key), Component.literal(HitSeries.format(before) + unit), Component.literal(HitSeries.format(after) + unit),
                Float.compare(after, before)));
    }

    private static Component plain(float value) {
        return Component.literal(HitSeries.format(value));
    }

    /** What the defence leaves of a blow. */
    private static Component damage(float defence) {
        return Component.literal(-Math.round(100 * (1 - Protection.defence(defence))) + " %");
    }

    private static void element(List<PanelLine> lines, WeaponStats before, WeaponStats after) {
        var old = before == null ? null : before.element().orElse(null);
        var other = after == null ? null : after.element().orElse(null);
        if (old != null || other != null) {
            boolean comparable = old == null || other == null || old.type() == other.type();
            lines.add(new PanelLine.Value(name("element"), charge(old), charge(other),
                    comparable ? Float.compare(other == null ? 0 : other.value(), old == null ? 0 : old.value()) : 0));
        }
    }

    private static Component charge(WeaponStats.Charge charge) {
        return charge == null ? NOTHING : Component.empty().append(Names.text(charge.type())).append(" " + HitSeries.format(charge.value()));
    }

    private static int edgeLevel(Player player) {
        return Equipment.weapon(player).isEmpty() ? -1 : Weapons.edge(player).level(Weapons.edgeLost(player)).ordinal();
    }

    private static Component edge(Player player) {
        return Equipment.weapon(player).isEmpty() ? NOTHING : Names.text(Weapons.edge(player).level(Weapons.edgeLost(player)));
    }
}
