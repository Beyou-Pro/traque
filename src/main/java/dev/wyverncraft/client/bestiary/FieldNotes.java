package dev.wyverncraft.client.bestiary;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.bestiary.BeastPage.Material;
import dev.wyverncraft.bestiary.BeastPage.Source;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.bestiary.BestiaryArt.Mark;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hunt.rules.Tally;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The last two pages of a species in the {@link BestiaryScreen}: its attacks on the left, what it gives and the hunts of the reader on the right. */
final class FieldNotes {
    private static final int LIST_TOP = 30;
    private static final int ATTACK = 37, ATTACKS = 4, ADVICE_LINES = 3;
    private static final int MATERIAL = 18, MATERIALS = 6, ICON = 19;
    private static final int HUNTS_TOP = 143, HUNTS_ROWS = 156;

    private int attack, material;

    void fromTheTop() {
        attack = material = 0;
    }

    /** @return false when there is nothing more to see that way */
    boolean scrolled(Subject shown, boolean right, int by) {
        int before = right ? material : attack;
        int after = Mth.clamp(before + by, 0, Math.max(0, right ? shown.page.materials().size() - MATERIALS : shown.attacks.size() - ATTACKS));
        if (right) {
            material = after;
        } else {
            attack = after;
        }
        return after != before;
    }

    /** @param help what to write next to the mouse */
    void draw(GuiGraphics graphics, Font font, Subject shown, int left, int top, int mouseX, int mouseY, List<Component> help) {
        attacks(graphics, font, shown, left + BestiaryScreen.LEFT_PAGE, top, mouseX, mouseY, help);
        materials(graphics, font, shown, left + BestiaryScreen.RIGHT_PAGE, top, mouseX, mouseY, help);
        hunts(graphics, font, shown.page.tally(), left + BestiaryScreen.RIGHT_PAGE, top);
    }

    private void attacks(GuiGraphics graphics, Font font, Subject shown, int x, int top, int mouseX, int mouseY, List<Component> help) {
        BestiaryArt.heading(graphics, font, Component.translatable("bestiary.wyverncraft.attacks"), x, top + BestiaryScreen.PAGE_TOP, BestiaryScreen.PAGE);
        List<Subject.Attack> all = shown.attacks;
        for (int i = attack; i < Math.min(all.size(), attack + ATTACKS); i++) {
            Subject.Attack one = all.get(i);
            int y = top + LIST_TOP + (i - attack) * ATTACK;
            if (BestiaryScreen.inside(mouseX, mouseY, x, y, BestiaryScreen.PAGE, ATTACK)) {
                graphics.fill(x, y, x + BestiaryScreen.PAGE, y + ATTACK - 1, BestiaryArt.LIT);
                details(one, help);
            }
            String damage = String.valueOf(Math.round(one.damage()));
            BestiaryArt.fitted(graphics, font, one.name(), x, y + 1, BestiaryScreen.PAGE - font.width(damage) - 6, BestiaryArt.HEADING);
            graphics.drawString(font, damage, x + BestiaryScreen.PAGE - font.width(damage), y + 1, BestiaryArt.BAD, false);
            Component advice = one.advice() != null ? one.advice() : ready(one);
            List<FormattedCharSequence> lines = font.split(advice, BestiaryScreen.PAGE);
            for (int line = 0; line < Math.min(ADVICE_LINES, lines.size()); line++) {
                graphics.drawString(font, lines.get(line), x, y + 10 + line * font.lineHeight, BestiaryArt.INK, false);
            }
        }
        int from = top + LIST_TOP;
        Panel.bar(graphics, x + BestiaryScreen.PAGE + 3, from, from + ATTACKS * ATTACK, attack * ATTACK, all.size() * ATTACK);
    }

    private static Component ready(Subject.Attack attack) {
        return Component.translatable("bestiary.wyverncraft.attack.ready", BestiaryScreen.decimal(attack.strikes().getFirst().hitsFrom() / 20.0));
    }

    private static void details(Subject.Attack attack, List<Component> help) {
        help.add(attack.name());
        List<String> damage = attack.strikes().stream().map(strike -> String.valueOf(Math.round(strike.damage()))).toList();
        help.add(Component.translatable("bestiary.wyverncraft.attack.damage", String.join(" + ", damage)).withStyle(ChatFormatting.RED));
        attack.strikes().stream().flatMap(strike -> strike.harm().elements().keySet().stream()).distinct().sorted()
                .forEach(element -> help.add(Component.translatable("bestiary.wyverncraft.attack.element", Names.text(element)).withStyle(ChatFormatting.GRAY)));
        if (attack.strikes().stream().anyMatch(BeastMove::heavy)) {
            help.add(Component.translatable("bestiary.wyverncraft.attack.throws").withStyle(ChatFormatting.GOLD));
        }
        help.add(ready(attack).copy().withStyle(ChatFormatting.GRAY));
    }

    private void materials(GuiGraphics graphics, Font font, Subject shown, int x, int top, int mouseX, int mouseY, List<Component> help) {
        BestiaryArt.heading(graphics, font, Component.translatable("bestiary.wyverncraft.materials"), x, top + BestiaryScreen.PAGE_TOP, BestiaryScreen.PAGE);
        List<Material> all = shown.page.materials();
        if (all.isEmpty()) {
            graphics.drawString(font, Component.translatable("bestiary.wyverncraft.materials.none"), x, top + LIST_TOP + 2, BestiaryArt.FAINT, false);
        }
        for (int i = material; i < Math.min(all.size(), material + MATERIALS); i++) {
            Material one = all.get(i);
            int y = top + LIST_TOP + (i - material) * MATERIAL;
            var stack = new ItemStack(one.item());
            if (BestiaryScreen.inside(mouseX, mouseY, x, y, BestiaryScreen.PAGE, MATERIAL)) {
                graphics.fill(x, y, x + BestiaryScreen.PAGE, y + MATERIAL - 1, BestiaryArt.LIT);
                help.add(stack.getHoverName());
                one.sources().forEach(source -> details(shown, source, help));
            }
            graphics.renderItem(stack, x, y);
            BestiaryArt.fitted(graphics, font, stack.getHoverName(), x + ICON, y, BestiaryScreen.PAGE - ICON, BestiaryArt.INK);
            sources(graphics, font, shown, one.sources(), x + ICON, y + 9, x + BestiaryScreen.PAGE);
        }
        int from = top + LIST_TOP;
        Panel.bar(graphics, x + BestiaryScreen.PAGE + 3, from, from + MATERIALS * MATERIAL, material * MATERIAL, all.size() * MATERIAL);
    }

    /** The best one, then those that still fit on the line. */
    private static void sources(GuiGraphics graphics, Font font, Subject shown, List<Source> sources, int x, int y, int right) {
        for (int i = 0; i < sources.size(); i++) {
            Source source = sources.get(i);
            Component text = Component.translatable("bestiary.wyverncraft.source",
                    source.isCarving() ? Component.translatable("bestiary.wyverncraft.carving") : part(shown, source), source.percent());
            int mark = source.isCarving() ? 0 : BestiaryArt.MARK + 1, more = i < sources.size() - 1 ? font.width("…") : 0;
            if (i > 0 && x + mark + font.width(text) + more > right) {
                graphics.drawString(font, "…", x, y, BestiaryArt.FAINT, false);
                return;
            }
            if (mark > 0) {
                BestiaryArt.mark(graphics, isSevered(shown, source) ? Mark.SEVERED : Mark.BREAKS, x, y - 1);
            }
            graphics.drawString(font, text, x + mark, y, source.isCarving() ? BestiaryArt.FAINT : BestiaryArt.GOOD, false);
            x += mark + font.width(text) + 4;
        }
    }

    private static void details(Subject shown, Source source, List<Component> help) {
        Component way = source.isCarving() ? Component.translatable("bestiary.wyverncraft.source.carving", shown.beast().species().carvings())
                : Component.translatable("bestiary.wyverncraft.source." + (isSevered(shown, source) ? "severing" : "breaking"), part(shown, source));
        help.add(way.copy().withStyle(ChatFormatting.GRAY));
        Component count = source.least() == source.most() ? Component.literal(String.valueOf(source.least()))
                : Component.translatable("bestiary.wyverncraft.source.range", source.least(), source.most());
        help.add(Component.literal("  ").append(Component.translatable("bestiary.wyverncraft.source.chances", source.percent(), count)).withStyle(ChatFormatting.WHITE));
    }

    /** The parts of this kind that break. */
    private static List<Subject.Row> parts(Subject shown, Source source) {
        return shown.rows.stream().filter(row -> row.part().kind().name().equals(source.part()) && row.part().strength() < Float.POSITIVE_INFINITY).toList();
    }

    private static Component part(Subject shown, Source source) {
        return ComponentUtils.formatList(parts(shown, source), Component.literal(", "), Subject.Row::name);
    }

    private static boolean isSevered(Subject shown, Source source) {
        return parts(shown, source).stream().anyMatch(row -> row.part().severed() != null);
    }

    private static void hunts(GuiGraphics graphics, Font font, Tally tally, int x, int top) {
        BestiaryArt.heading(graphics, font, Component.translatable("bestiary.wyverncraft.hunts"), x, top + HUNTS_TOP, BestiaryScreen.PAGE);
        BestiaryScreen.stat(graphics, font, x, top + HUNTS_ROWS, "won", String.valueOf(tally.hunts()));
        String tallest = tally.tallest() > 0 ? Component.translatable("bestiary.wyverncraft.tallest.value", BestiaryScreen.decimal(tally.tallest())).getString()
                : tally.hunts() > 0 ? Component.translatable("bestiary.wyverncraft.tallest.unknown").getString() : "-";
        BestiaryScreen.stat(graphics, font, x, top + HUNTS_ROWS + BestiaryScreen.STAT, "tallest", tallest);
    }
}
