package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.rules.SetGrid;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;

/** The rows of the catalogue on the screen: a list of names, or one line for each set with one column for each place. */
final class CatalogueView {
    static final int ROW = 18;
    /** In the grid of the sets: the name of a set, then the icons of its pieces. */
    private static final int SET = 12, CELL_X = 6, CELL = 24, CELL_HEIGHT = 22;

    private final ForgeCatalogue catalogue;
    private final Font font;
    private final ScreenRectangle area;
    private int scroll;

    /** @param from the one that this takes the place of, in a window of another size, or null */
    CatalogueView(ForgeCatalogue catalogue, Font font, ScreenRectangle area, CatalogueView from) {
        this.catalogue = catalogue;
        this.font = font;
        this.area = area;
        scroll = from == null ? 0 : from.scroll;
    }

    boolean isOver(double mouseX, double mouseY) {
        return area.containsPoint((int) mouseX, (int) mouseY);
    }

    void scroll(double steps) {
        scroll -= (int) (steps * (catalogue.tab().isGrid ? CELL_HEIGHT : ROW));
    }

    void backToTop() {
        scroll = 0;
    }

    /** To call when the rows or the scroll changed. */
    void clamp() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, height() - area.height()));
    }

    private int height() {
        return catalogue.tab().isGrid ? CELL_HEIGHT * catalogue.grid().size() + SET * (int) catalogue.grid().stream().map(SetGrid.Line::set).distinct().count()
                : ROW * catalogue.rows().size();
    }

    /** Null when the pointer is elsewhere. */
    ForgeCatalogue.Row at(double mouseX, double mouseY) {
        int y = (int) mouseY - area.top() + scroll;
        if (!isOver(mouseX, mouseY)) {
            return null;
        }
        if (!catalogue.tab().isGrid) {
            return y / ROW < catalogue.rows().size() ? catalogue.rows().get(y / ROW) : null;
        }
        // The frame around an icon is part of it.
        int x = (int) mouseX - area.left() - CELL_X + 2;
        String set = null;
        for (var line : catalogue.grid()) {
            if (!line.set().equals(set)) {
                set = line.set();
                y -= SET;
            }
            if (y >= 0 && y < CELL_HEIGHT) {
                return x >= 0 && x / CELL < SetGrid.COLUMNS ? line.cells().get(x / CELL) : null;
            }
            y -= CELL_HEIGHT;
        }
        return null;
    }

    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(area.left(), area.top(), area.right(), area.bottom(), Panel.WELL);
        graphics.enableScissor(area.left(), area.top(), area.right(), area.bottom());
        ForgeCatalogue.Row hovered = at(mouseX, mouseY);
        if (catalogue.tab().isGrid) {
            grid(graphics, hovered);
        } else {
            list(graphics, hovered);
        }
        graphics.disableScissor();
        Panel.bar(graphics, area.right(), area.top(), area.bottom(), scroll, height());
        if (catalogue.rows().isEmpty()) {
            var text = font.split(Component.translatable(catalogue.tab() == ForgeTab.SOCKETS ? "forge.wyverncraft.no_socket" : "forge.wyverncraft.nothing"),
                    area.width() - 8);
            for (int i = 0; i < text.size(); i++) {
                graphics.drawString(font, text.get(i), area.left() + 4, area.top() + 4 + 10 * i, Panel.FAINT);
            }
        }
    }

    private void list(GuiGraphics graphics, ForgeCatalogue.Row hovered) {
        int x = area.left();
        List<ForgeCatalogue.Row> rows = catalogue.rows();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            int y = area.top() + i * ROW - scroll;
            if (y + ROW <= area.top() || y >= area.bottom()) {
                continue;
            }
            boolean chosen = row.key().equals(catalogue.chosen());
            if (chosen || row == hovered) {
                graphics.fill(x, y, area.right(), y + ROW, chosen ? ForgeMarks.CHOSEN : ForgeMarks.HOVERED);
            }
            graphics.renderItem(row.icon(), x + 1, y + 1);
            graphics.renderItemDecorations(font, row.icon(), x + 1, y + 1);
            wished(graphics, row, x + 1, y + 1);
            ForgeMarks.name(graphics, font, row.name(), x + 20, y + 5, 9, area.width() - 23, row.locked() ? Panel.BAD : row.ready() ? Panel.TEXT : Panel.FAINT);
        }
    }

    private void grid(GuiGraphics graphics, ForgeCatalogue.Row hovered) {
        int x = area.left(), y = area.top() - scroll;
        String set = null;
        for (var line : catalogue.grid()) {
            if (!line.set().equals(set)) {
                set = line.set();
                var name = font.split(ForgeCatalogue.setName(set), area.width() - CELL_X - 4);
                graphics.drawString(font, name.getFirst(), x + CELL_X - 2, y + 3, Panel.HEADING);
                y += SET;
            }
            for (int column = 0; column < SetGrid.COLUMNS; column++) {
                cell(graphics, line.cells().get(column), x + CELL_X + column * CELL, y + 3, hovered);
            }
            y += CELL_HEIGHT;
        }
    }

    /** @param row null for a place that the set leaves empty */
    private void cell(GuiGraphics graphics, ForgeCatalogue.Row row, int x, int y, ForgeCatalogue.Row hovered) {
        if (row == null) {
            graphics.fill(x, y, x + 16, y + 16, ForgeMarks.HOVERED & 0x60FFFFFF);
            return;
        }
        graphics.renderItem(row.icon(), x, y);
        graphics.renderItemDecorations(font, row.icon(), x, y);
        if (!row.ready()) {
            ForgeMarks.outOfReach(graphics, x, y);
        }
        if (row.owned()) {
            ForgeMarks.mark(graphics, x + 9, y + 10, ForgeMarks.OWNED, 0xFF000000 | Panel.GOOD);
        }
        if (row.locked()) {
            ForgeMarks.mark(graphics, x + 9, y + 1, ForgeMarks.LOCK, 0xFF000000 | Panel.BAD);
        }
        wished(graphics, row, x, y);
        if (row.key().equals(catalogue.chosen())) {
            ForgeMarks.outline(graphics, x - 2, y - 2, 20, ForgeMarks.PICKED);
        } else if (row == hovered) {
            ForgeMarks.outline(graphics, x - 2, y - 2, 20, ForgeMarks.LIT);
        }
    }

    private static void wished(GuiGraphics graphics, ForgeCatalogue.Row row, int x, int y) {
        if (row.key() instanceof ResourceLocation id && ClientWishes.has(id)) {
            ForgeMarks.mark(graphics, x + 1, y + 10, ForgeMarks.WISHED, ForgeMarks.PICKED);
        }
    }
}
