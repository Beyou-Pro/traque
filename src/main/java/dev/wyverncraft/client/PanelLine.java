package dev.wyverncraft.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** One line of a panel that says what equipment is worth, at the Forge or beside the inventory. */
public interface PanelLine {
    int STEP = 10;
    /** Kept free for the scroll bar. */
    int MARGIN = 5;

    int height();

    void draw(GuiGraphics graphics, Font font, int x, int y, int width);

    default ItemStack icon() {
        return ItemStack.EMPTY;
    }

    default boolean chosen() {
        return false;
    }

    /** Null for a line that only says something. */
    @Nullable
    default Runnable click() {
        return null;
    }

    /** What to say about it under the pointer. */
    default List<Component> help() {
        return List.of();
    }

    record Text(ItemStack icon, List<FormattedCharSequence> text, int indent, int color, boolean chosen, @Nullable Runnable click) implements PanelLine {
        @Override
        public int height() {
            return icon.isEmpty() ? STEP * text.size() : Math.max(18, 6 + STEP * text.size());
        }

        @Override
        public void draw(GuiGraphics graphics, Font font, int x, int y, int width) {
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, x + 1, y + 1);
                RarityFrame.draw(graphics, icon, x + 1, y + 1);
            }
            int up = icon.isEmpty() ? 1 : text.size() == 1 ? 5 : 3;
            for (int i = 0; i < text.size(); i++) {
                graphics.drawString(font, text.get(i), x + indent, y + up + STEP * i, color);
            }
        }
    }

    /** "Before > after", or a single value when nothing changes. */
    private static void values(GuiGraphics graphics, Font font, Component before, Component after, int better, int right, int y) {
        boolean same = before.getString().equals(after.getString());
        int x = right - font.width(after);
        graphics.drawString(font, after, x, y, same ? Panel.TEXT : better > 0 ? Panel.GOOD : better < 0 ? Panel.BAD : Panel.HEADING);
        if (!same) {
            x -= font.width(" > ");
            graphics.drawString(font, " > ", x, y, Panel.FAINT);
            graphics.drawString(font, before, x - font.width(before), y, Panel.FAINT);
        }
    }

    /** @param better positive when what comes is better, negative when it is worse */
    record Value(Component name, Component before, Component after, int better) implements PanelLine {
        @Override
        public int height() {
            return STEP + 1;
        }

        @Override
        public void draw(GuiGraphics graphics, Font font, int x, int y, int width) {
            graphics.drawString(font, name, x + 6, y + 1, Panel.TEXT);
            values(graphics, font, before, after, better, x + width - MARGIN, y + 1);
        }
    }

    /** A skill, with a square for each of its levels. */
    record Level(String skill, Component name, int before, int after, int most, List<Component> help) implements PanelLine {
        private static final int SQUARE = 5, EMPTY = 0xFF3A322B, FULL = 0xFFD9862E;

        @Override
        public int height() {
            return 23;
        }

        @Override
        public void draw(GuiGraphics graphics, Font font, int x, int y, int width) {
            SkillsScreen.icon(graphics, skill, x + 3, y + 2);
            graphics.drawString(font, cut(font, width - 16 - MARGIN), x + 16, y + 3, after > before ? Panel.GOOD : after < before ? Panel.BAD : Panel.TEXT);
            for (int i = 0; i < most; i++) {
                int from = x + 16 + i * (SQUARE + 2);
                graphics.fill(from, y + 14, from + SQUARE, y + 14 + SQUARE, i < Math.min(before, after) ? FULL
                        : i < after ? 0xFF000000 | Panel.GOOD : i < before ? 0xFF000000 | Panel.BAD : EMPTY);
            }
            values(graphics, font, Component.literal(String.valueOf(before)), Component.literal(String.valueOf(after)), after - before, x + width - MARGIN, y + 13);
        }

        /** The help says the whole name. */
        private String cut(Font font, int width) {
            String text = name.getString();
            return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
        }
    }
}
