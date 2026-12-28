package dev.wyverncraft.client.bestiary;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The pictures of the bestiary, all on the sheet that tools/make_bestiary.py draws, and the ink of its words. */
final class BestiaryArt {
    static final int BOOK_WIDTH = 308, BOOK_HEIGHT = 206, FRAME_WIDTH = 130, FRAME_HEIGHT = 92, MARK = 9;
    static final int INK = 0xFF3E2A1C, FAINT = 0xFF8A6E4B, HEADING = 0xFF7A2A1E, GOOD = 0xFF2F6B2A, BAD = 0xFFA33A28, LINE = 0xFFB29262, EMPTY = 0xFFDCC89C, LIT = 0x40FFF2C0;

    private static final ResourceLocation SHEET = Wyverncraft.id("textures/gui/bestiary.png");
    private static final int SHEET_WIDTH = 512, SHEET_HEIGHT = 256, FRAME_LEFT = 312, MARKS_TOP = 208, MARK_STEP = 10;

    /** In the order of the sheet. */
    enum Mark {
        FIRE, WATER, THUNDER, ICE, VOID, SEVERING, CRUSHING, PIERCING, BREAKS, SEVERED, STAR, NO_STAR, NONE, UNKNOWN;

        static Mark of(Element element) {
            return valueOf(element.name());
        }

        static Mark of(PhysicalType type) {
            return valueOf(type.name());
        }
    }

    private BestiaryArt() {}

    static void book(GuiGraphics graphics, int x, int y) {
        graphics.blit(SHEET, x, y, 0, 0, BOOK_WIDTH, BOOK_HEIGHT, SHEET_WIDTH, SHEET_HEIGHT);
    }

    static void frame(GuiGraphics graphics, int x, int y) {
        graphics.blit(SHEET, x, y, FRAME_LEFT, 0, FRAME_WIDTH, FRAME_HEIGHT, SHEET_WIDTH, SHEET_HEIGHT);
    }

    static void mark(GuiGraphics graphics, Mark mark, int x, int y) {
        graphics.blit(SHEET, x, y, mark.ordinal() * MARK_STEP, MARKS_TOP, MARK, MARK, SHEET_WIDTH, SHEET_HEIGHT);
    }

    /** Large, in the middle, and never wider than this. */
    static void title(GuiGraphics graphics, Font font, Component text, int middle, int y, int width) {
        float scale = Math.min(1.5f, (float) width / font.width(text));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(middle, y, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, -font.width(text) / 2, 0, HEADING, false);
        pose.popPose();
    }

    /** On one line, a little smaller when it is wider than this. */
    static void fitted(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        float scale = Math.min(1, (float) width / font.width(text));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y + font.lineHeight * (1 - scale) / 2, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    /** A word above a line. */
    static void heading(GuiGraphics graphics, Font font, Component text, int x, int y, int width) {
        graphics.drawString(font, text, x, y, HEADING, false);
        graphics.fill(x, y + 10, x + width, y + 11, LINE);
    }
}
