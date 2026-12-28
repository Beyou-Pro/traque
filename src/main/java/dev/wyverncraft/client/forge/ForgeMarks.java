package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.Panel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The colours and the signs that every part of the forge draws the same way. */
final class ForgeMarks {
    static final int CHOSEN = 0xFF5A4630, HOVERED = 0xFF3A322B, PICKED = 0xFFF2D98A, LIT = 0xFFFFFFFF;
    /** Six pixels by five, a bit for each. */
    static final int OWNED = 0b000001_000010_100100_011000_010000, LOCK = 0b001100_010010_111111_110011_111111,
            WISHED = 0b110110_111110_111110_011100_001000;
    private static final int OUT_OF_REACH = 0x68191614;
    /** In front of the icons and of their frame. */
    private static final int OVER = 250;

    private ForgeMarks() {}

    /** On one line, or on two around the same height. */
    static void name(GuiGraphics graphics, Font font, Component text, int x, int y, int step, int width, int color) {
        var lines = font.split(text, width);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x, lines.size() == 1 ? y : y - step / 2 + step * i, color);
        }
    }

    /** One line, cut when it is too long. */
    static void line(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        if (font.width(text) <= width) {
            graphics.drawString(font, text, x, y, color);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(text.getString(), width - font.width("...")) + "...", x, y, color);
        }
    }

    static void outline(GuiGraphics graphics, int x, int y, int size, int color) {
        graphics.fill(x, y, x + size, y + 1, OVER, color);
        graphics.fill(x, y + size - 1, x + size, y + size, OVER, color);
        graphics.fill(x, y, x + 1, y + size, OVER, color);
        graphics.fill(x + size - 1, y, x + size, y + size, OVER, color);
    }

    /** Darkens an icon that cannot be made yet. */
    static void outOfReach(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 16, y + 16, OVER, OUT_OF_REACH);
    }

    /** A sign of 6 by 5 on a dark ground. */
    static void mark(GuiGraphics graphics, int x, int y, int bits, int color) {
        graphics.fill(x - 1, y - 1, x + 7, y + 6, OVER, Panel.WELL);
        for (int i = 0; i < 30; i++) {
            if ((bits >> 29 - i & 1) != 0) {
                graphics.fill(x + i % 6, y + i / 6, x + i % 6 + 1, y + i / 6 + 1, OVER, color);
            }
        }
    }
}
