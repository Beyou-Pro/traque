package dev.wyverncraft.client;

import net.minecraft.client.gui.GuiGraphics;

/** The look that our screens share. */
public final class Panel {
    public static final int EDGE = 0xFF8A6E4B, WELL = 0xFF191614;
    public static final int TEXT = 0xF0E6D8, FAINT = 0x9A8F82, GOOD = 0x7FC97A, BAD = 0xE07A6A, HEADING = 0xD9A860;
    private static final int BACK = 0xFF2A2522, BAR = 0xFF8A7A66;

    private Panel() {}

    public static void frame(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, EDGE);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, BACK);
    }

    /** The same, for a panel that lets the world behind it be seen. */
    public static void light(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, BACK & 0xFFFFFF | 0xC8000000);
        graphics.renderOutline(x, y, width, height, EDGE);
    }

    /** How far something was scrolled, only when it does not fit. */
    public static void bar(GuiGraphics graphics, int right, int top, int bottom, int scroll, int length) {
        int seen = bottom - top;
        if (length > seen) {
            int from = top + seen * scroll / length;
            graphics.fill(right - 2, from, right, Math.min(bottom, from + Math.max(8, seen * seen / length)), BAR);
        }
    }
}
