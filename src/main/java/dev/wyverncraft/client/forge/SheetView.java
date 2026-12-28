package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.PanelLine;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.Mth;

import java.util.List;

/** The lines on the right side, whatever they speak of. */
final class SheetView {
    private static final int SCROLL_STEP = 12;

    private final Font font;
    private final ScreenRectangle area;
    private List<PanelLine> lines = List.of();
    private int scroll;

    /** @param from the one that this takes the place of, in a window of another size, or null */
    SheetView(Font font, ScreenRectangle area, SheetView from) {
        this.font = font;
        this.area = area;
        scroll = from == null ? 0 : from.scroll;
    }

    void show(List<PanelLine> lines) {
        this.lines = lines;
        scroll = Mth.clamp(scroll, 0, Math.max(0, height() - area.height()));
    }

    void backToTop() {
        scroll = 0;
    }

    void scroll(double steps) {
        scroll -= (int) (steps * SCROLL_STEP);
    }

    private int height() {
        return lines.stream().mapToInt(PanelLine::height).sum();
    }

    boolean isOver(double mouseX, double mouseY) {
        return area.containsPoint((int) mouseX, (int) mouseY);
    }

    /** Null when the pointer is elsewhere. */
    PanelLine at(double mouseX, double mouseY) {
        int y = (int) mouseY - area.top() + scroll;
        if (isOver(mouseX, mouseY)) {
            for (PanelLine line : lines) {
                if (y < line.height()) {
                    return line;
                }
                y -= line.height();
            }
        }
        return null;
    }

    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(area.left(), area.top(), area.right(), area.bottom(), Panel.WELL);
        graphics.enableScissor(area.left(), area.top(), area.right(), area.bottom());
        PanelLine under = at(mouseX, mouseY);
        int y = area.top() - scroll;
        for (PanelLine line : lines) {
            if (y + line.height() > area.top() && y < area.bottom()) {
                if (line.chosen() || line.click() != null && line == under) {
                    graphics.fill(area.left(), y, area.right(), y + line.height(), line.chosen() ? ForgeMarks.CHOSEN : ForgeMarks.HOVERED);
                }
                line.draw(graphics, font, area.left(), y, area.width());
            }
            y += line.height();
        }
        graphics.disableScissor();
        Panel.bar(graphics, area.right(), area.top(), area.bottom(), scroll, height());
    }
}
