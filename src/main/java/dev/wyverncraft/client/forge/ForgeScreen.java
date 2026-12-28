package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.HunterStatus;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.PanelLine;
import dev.wyverncraft.client.rules.SetGrid;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.ForgeAnswer;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeStatus;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The catalogue on the left, what is chosen on the right, and at the bottom the wishlist. Beside them the hunter tries on what is
 * chosen. It fits in the smallest window of the game, 320 by 240: there, the hunter is on a page of the right side.
 */
public final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int WIDTH = 308, HEIGHT = 220, BORDER = 6;
    /** What a larger window adds: room for the hunter on the left, and longer lists. */
    private static final int HUNTER_WIDTH = 110, SIDE = HUNTER_WIDTH + BORDER, MOST_MORE = 80, AROUND = 20;
    private static final int TAB = 20, TAB_STEP = 22;
    private static final int LIST_WIDTH = 130, LIST_TOP = 65, LIST_BOTTOM = 191, ROW = 18;
    /** In the grid of the sets: the name of a set, then the icons of its pieces. */
    private static final int SET = 12, CELL_X = 6, CELL = 24, CELL_HEIGHT = 22, WISH = 20;
    private static final int SHEET_X = 142, SHEET_WIDTH = 160, SHEET_TOP = 28, SHEET_BOTTOM = 168;
    /** Under the name, above the line that says what is wrong. */
    private static final int LINES_TOP = SHEET_TOP + 23, LINES_BOTTOM = SHEET_BOTTOM - 12;
    private static final int BUTTON_Y = 171, WISHES_Y = 196;
    private static final int SCROLL_STEP = 12, DONE_TICKS = 40;

    private static final int CHOSEN = 0xFF5A4630, HOVERED = 0xFF3A322B, PICKED = 0xFFF2D98A, OUT_OF_REACH = 0x68191614;
    /** Six pixels by five, a bit for each. */
    private static final int OWNED = 0b000001_000010_100100_011000_010000, LOCK = 0b001100_010010_111111_110011_111111,
            WISHED = 0b110110_111110_111110_011100_001000;
    /** In front of the icons and of their frame. */
    private static final int OVER = 250;

    /** What the right side says. The last one is only there when the hunter has no room of their own. */
    private enum Page { SHEET, SKILLS, STATUS, LOOK }


    final ForgeCatalogue catalogue = new ForgeCatalogue(this);
    private final ForgeSheet sheet = new ForgeSheet(this);
    private EditBox search;
    private Checkbox ready;
    private Button work, wish, whole;
    private int listScroll, sheetScroll;
    /** Left of the catalogue, and how much taller than the smallest window this one is. */
    private int left, more;
    private Set<ResourceLocation> readyWishes = Set.of();
    private Page page = Page.SHEET;
    private List<PanelLine> lines = List.of();
    private Mannequin mannequin;
    /** Whether the hunter tries on all the set of what is chosen. */
    private boolean wholeSet;
    private boolean turning;
    Map<ResourceLocation, Component> locked = Map.of();
    /** Between an order and its answer. */
    private boolean waiting;
    /** Ticks left to say that the last order was carried out. */
    private int done;
    /** Why the last order was refused, although it looked right here. */
    private ForgeOutcome refusal = ForgeOutcome.DONE;

    public ForgeScreen(ForgeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        boolean side = width >= WIDTH + SIDE + 2;
        more = Mth.clamp(height - HEIGHT - AROUND, 0, MOST_MORE);
        imageWidth = WIDTH + (side ? SIDE : 0);
        imageHeight = HEIGHT + more;
        super.init();
        left = leftPos + imageWidth - WIDTH;
        if (side && page == Page.LOOK) {
            page = Page.SHEET;
        }
        if (mannequin == null) {
            mannequin = new Mannequin(minecraft.player);
        }
        String text = search == null ? "" : search.getValue();
        boolean onlyReady = ready != null && ready.selected();
        search = addRenderableWidget(new EditBox(font, left + BORDER + 1, topPos + 29, LIST_WIDTH - 2, 14, Component.translatable("forge.wyverncraft.search")));
        search.setHint(Component.translatable("forge.wyverncraft.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setMaxLength(50);
        search.setValue(text);
        search.setResponder(value -> {
            refresh();
            catalogue.chooseShown();
            chosen();
        });
        ready = addRenderableWidget(Checkbox.builder(Component.translatable("forge.wyverncraft.ready"), font).pos(left + BORDER, topPos + 46)
                .maxWidth(LIST_WIDTH - 20).selected(onlyReady).onValueChange((box, value) -> refresh()).build());
        work = addRenderableWidget(Button.builder(Component.empty(), button -> sheet.confirm()).bounds(left + SHEET_X, topPos + BUTTON_Y + more, 96, 20).build());
        wish = addRenderableWidget(Button.builder(Component.empty(), button -> toggleWish()).bounds(left + SHEET_X + 100, topPos + BUTTON_Y + more, 60, 20).build());
        whole = addRenderableWidget(Button.builder(Component.empty(), button -> {
            wholeSet = !wholeSet;
            refresh();
        }).bounds(hunterX(), hunterBottom() - 20, hunterWidth(), 20).build());
        refresh();
    }

    // What the server says

    public static void onAnswer(ForgeAnswer message) {
        if (Minecraft.getInstance().screen instanceof ForgeScreen screen && screen.menu.containerId == message.menu()) {
            screen.menu.follow(message.next());
            screen.waiting = false;
            screen.refusal = message.outcome();
            screen.done = message.outcome() == ForgeOutcome.DONE ? DONE_TICKS : 0;
            screen.refresh();
        }
    }

    public static void onStatus(ForgeStatus message) {
        if (Minecraft.getInstance().screen instanceof ForgeScreen screen && screen.menu.containerId == message.menu()) {
            screen.locked = message.locked();
            screen.refresh();
        }
    }

    /** An order is on its way. */
    void sent() {
        waiting = true;
        refusal = ForgeOutcome.DONE;
        done = 0;
    }

    private void toggleWish() {
        var recipe = catalogue.recipe();
        if (recipe != null) {
            ClientWishes.ask(recipe.id(), !ClientWishes.has(recipe.id()));
        }
    }

    // Keeping up with the inventory

    @Override
    protected void containerTick() {
        done = Math.max(0, done - 1);
        refresh();
    }

    String searched() {
        return search.getValue().strip();
    }

    boolean onlyReady() {
        return ready.selected();
    }

    private void refresh() {
        catalogue.refresh();
        sheet.refresh();
        ready.visible = catalogue.tab() != ForgeCatalogue.SOCKETS;
        readyWishes = ClientWishes.recipes().stream().filter(catalogue::isReady).map(RecipeHolder::id).collect(Collectors.toSet());
        tryOn();
        lines = switch (page) {
            case SHEET -> sheet.lines();
            case SKILLS -> compared(HunterStatus.skills(minecraft.player, mannequin));
            case STATUS -> compared(HunterStatus.status(minecraft.player, mannequin));
            case LOOK -> List.of();
        };
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, listHeight() - (listBottom() - LIST_TOP)));
        sheetScroll = Mth.clamp(sheetScroll, 0, Math.max(0, linesHeight() - (linesBottom() - LINES_TOP)));
        work.setMessage(sheet.verb());
        work.active = !waiting && sheet.canWork();
        var recipe = catalogue.recipe();
        boolean wished = recipe != null && ClientWishes.has(recipe.id());
        wish.active = recipe != null;
        wish.setMessage(Component.translatable(wished ? "forge.wyverncraft.unwish" : "forge.wyverncraft.wish"));
        wish.setTooltip(Tooltip.create(Component.translatable(wished ? "forge.wyverncraft.unwish.help" : "forge.wyverncraft.wish.help")));
    }

    // Trying on

    private boolean hasSide() {
        return imageWidth > WIDTH;
    }

    private int hunterX() {
        return hasSide() ? leftPos + BORDER : left + SHEET_X;
    }

    private int hunterWidth() {
        return hasSide() ? HUNTER_WIDTH : SHEET_WIDTH;
    }

    private int hunterTop() {
        return topPos + (hasSide() ? BORDER : LINES_TOP);
    }

    private int hunterBottom() {
        return topPos + (hasSide() ? HEIGHT + more - BORDER : linesBottom());
    }

    private boolean isOverHunter(double mouseX, double mouseY) {
        return (hasSide() || page == Page.LOOK) && mouseX >= hunterX() && mouseX < hunterX() + hunterWidth() && mouseY >= hunterTop() && mouseY < hunterBottom();
    }

    /** The set that can be tried on as a whole, or null. */
    private String wearableSet() {
        String set = Mannequin.canWear(sheet.made(), minecraft.player) ? ForgeCatalogue.set(sheet.made()) : null;
        return set != null && ForgeCatalogue.isSet(set) && ForgeCatalogue.pieces(set).size() > 1 ? set : null;
    }

    private void tryOn() {
        String set = wearableSet();
        List<ItemStack> tried = new ArrayList<>();
        if (set != null && wholeSet) {
            tried.addAll(ForgeCatalogue.pieces(set));
        }
        // After the others: it may be better than a new one.
        tried.add(sheet.made());
        mannequin.dress(tried);
        whole.visible = set != null && (hasSide() || page == Page.LOOK);
        whole.setMessage(Component.translatable(wholeSet ? "forge.wyverncraft.try_piece" : "forge.wyverncraft.try_set"));
    }

    /** Under a line that says with what. */
    private List<PanelLine> compared(List<PanelLine> effects) {
        String set = wearableSet();
        Component with = !Mannequin.canWear(sheet.made(), minecraft.player) ? Component.translatable("forge.wyverncraft.without")
                : Component.translatable("forge.wyverncraft.with", set != null && wholeSet ? ForgeCatalogue.setName(set) : sheet.made().getHoverName());
        List<PanelLine> all = new ArrayList<>();
        all.add(new PanelLine.Text(ItemStack.EMPTY, font.split(with, SHEET_WIDTH - PanelLine.MARGIN - 2), 2, Panel.HEADING, false, null));
        all.addAll(effects);
        if (effects.isEmpty()) {
            all.add(new PanelLine.Text(ItemStack.EMPTY, font.split(Component.translatable("skills.wyverncraft.none"), SHEET_WIDTH - PanelLine.MARGIN - 2), 2,
                    Panel.FAINT, false, null));
        }
        return all;
    }

    void chosen() {
        sheetScroll = 0;
        done = 0;
        refusal = ForgeOutcome.DONE;
        refresh();
    }

    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < ForgeCatalogue.TABS; i++) {
            if (isOver(mouseX, mouseY, BORDER + i * TAB_STEP, 4, TAB, TAB)) {
                graphics.renderTooltip(font, ForgeCatalogue.name(i), mouseX, mouseY);
            }
        }
        ForgeCatalogue.Row row = rowAt(mouseX, mouseY);
        PanelLine line = lineAt(mouseX, mouseY);
        var wished = wishAt(mouseX, mouseY);
        ItemStack under = wished != null ? wished.value().icon() : row != null && (catalogue.isGrid() || mouseX < left + BORDER + ROW) ? row.icon()
                : line != null && mouseX < left + SHEET_X + ROW ? line.icon()
                : isOver(mouseX, mouseY, SHEET_X, SHEET_TOP, ROW, 20) ? sheet.titleIcon() : ItemStack.EMPTY;
        if (!under.isEmpty()) {
            graphics.renderTooltip(font, under, mouseX, mouseY);
        } else if (line != null && !line.help().isEmpty()) {
            graphics.renderTooltip(font, line.help().stream().flatMap(text -> font.split(text, SHEET_WIDTH).stream()).toList(), DefaultTooltipPositioner.INSTANCE,
                    mouseX, mouseY);
        } else if (isOver(mouseX, mouseY, SHEET_X, linesBottom(), SHEET_WIDTH, 11) && font.width(message()) > SHEET_WIDTH) {
            graphics.renderTooltip(font, font.split(message(), SHEET_WIDTH), DefaultTooltipPositioner.INSTANCE, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Panel.frame(graphics, leftPos, topPos, imageWidth, imageHeight);
        for (int i = 0; i < ForgeCatalogue.TABS; i++) {
            int x = left + BORDER + i * TAB_STEP, y = topPos + 4;
            graphics.fill(x, y, x + TAB, y + TAB, i == catalogue.tab() ? Panel.EDGE : Panel.WELL);
            graphics.fill(x + 1, y + 1, x + TAB - 1, y + TAB - 1, i == catalogue.tab() ? CHOSEN : isOver(mouseX, mouseY, BORDER + i * TAB_STEP, 4, TAB, TAB) ? HOVERED : Panel.WELL);
            graphics.renderItem(ForgeCatalogue.icon(i), x + 2, y + 2);
        }
        pages(graphics, mouseX, mouseY);
        if (catalogue.isGrid()) {
            grid(graphics, mouseX, mouseY);
        } else {
            list(graphics, mouseX, mouseY);
        }
        if (page != Page.LOOK) {
            lines(graphics, mouseX, mouseY);
        }
        if (hasSide() || page == Page.LOOK) {
            graphics.fill(hunterX(), hunterTop(), hunterX() + hunterWidth(), hunterBottom(), Panel.WELL);
            mannequin.draw(graphics, hunterX(), hunterTop(), hunterX() + hunterWidth(), hunterBottom() - (whole.visible ? 20 : 0));
        }
        wishes(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(left - leftPos, 0, 0);
        if (catalogue.tab() == ForgeCatalogue.SOCKETS) {
            line(graphics, Component.translatable("forge.wyverncraft.sockets_help"), BORDER + 2, 51, LIST_WIDTH - 2, Panel.FAINT);
        }
        ItemStack icon = sheet.titleIcon();
        if (!icon.isEmpty()) {
            graphics.renderItem(icon, SHEET_X + 1, SHEET_TOP + 1);
            graphics.renderItemDecorations(font, icon, SHEET_X + 1, SHEET_TOP + 1);
            name(graphics, sheet.title(), SHEET_X + 21, SHEET_TOP + 5, 10, SHEET_WIDTH - 22, Panel.TEXT);
        }
        line(graphics, message(), SHEET_X, linesBottom() + 2, SHEET_WIDTH, done > 0 ? Panel.GOOD : Panel.BAD);
        graphics.pose().popPose();
    }

    /** What keeps the order from being carried out, or that it was. */
    private Component message() {
        ForgeOutcome outcome = done > 0 ? ForgeOutcome.DONE : refusal != ForgeOutcome.DONE && sheet.canWork() ? refusal : sheet.outcome();
        return outcome == null || outcome == ForgeOutcome.DONE && done == 0 ? Component.empty() : Component.translatable("forge.wyverncraft.outcome." + Names.of(outcome));
    }

    /** On one line, or on two around the same height. */
    private void name(GuiGraphics graphics, Component text, int x, int y, int step, int width, int color) {
        var lines = font.split(text, width);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x, lines.size() == 1 ? y : y - step / 2 + step * i, color);
        }
    }

    /** One line, cut when it is too long. */
    private void line(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        if (font.width(text) <= width) {
            graphics.drawString(font, text, x, y, color);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(text.getString(), width - font.width("...")) + "...", x, y, color);
        }
    }

    private void pages(GuiGraphics graphics, int mouseX, int mouseY) {
        int count = hasSide() ? Page.values().length - 1 : Page.values().length;
        for (int i = 0; i < count; i++) {
            int x = left + SHEET_X + SHEET_WIDTH * i / count, right = left + SHEET_X + SHEET_WIDTH * (i + 1) / count - 1, y = topPos + 5;
            boolean open = page.ordinal() == i;
            graphics.fill(x, y, right, y + 17, open ? CHOSEN : pageAt(mouseX, mouseY) == Page.values()[i] ? HOVERED : Panel.WELL);
            if (open) {
                graphics.fill(x, y + 16, right, y + 17, PICKED);
            }
            graphics.drawCenteredString(font, Component.translatable("forge.wyverncraft.page." + Names.of(Page.values()[i])), (x + right) / 2, y + 5, open ? Panel.TEXT : Panel.FAINT);
        }
    }

    /** One line for each set, one column for each place. */
    private void grid(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + BORDER, top = topPos + LIST_TOP, bottom = topPos + listBottom();
        graphics.fill(x, top, x + LIST_WIDTH, bottom, Panel.WELL);
        graphics.enableScissor(x, top, x + LIST_WIDTH, bottom);
        int y = top - listScroll;
        String set = null;
        for (var line : catalogue.grid()) {
            if (!line.set().equals(set)) {
                set = line.set();
                var name = font.split(ForgeCatalogue.setName(set), LIST_WIDTH - CELL_X - 4);
                graphics.drawString(font, name.getFirst(), x + CELL_X - 2, y + 3, Panel.HEADING);
                y += SET;
            }
            for (int column = 0; column < SetGrid.COLUMNS; column++) {
                cell(graphics, line.cells().get(column), x + CELL_X + column * CELL, y + 3, mouseX, mouseY);
            }
            y += CELL_HEIGHT;
        }
        graphics.disableScissor();
        Panel.bar(graphics, x + LIST_WIDTH, top, bottom, listScroll, listHeight());
        empty(graphics);
    }

    /** @param row null for a place that the set leaves empty */
    private void cell(GuiGraphics graphics, ForgeCatalogue.Row row, int x, int y, int mouseX, int mouseY) {
        if (row == null) {
            graphics.fill(x, y, x + 16, y + 16, HOVERED & 0x60FFFFFF);
            return;
        }
        graphics.renderItem(row.icon(), x, y);
        graphics.renderItemDecorations(font, row.icon(), x, y);
        if (!row.ready()) {
            graphics.fill(x, y, x + 16, y + 16, OVER, OUT_OF_REACH);
        }
        if (row.owned()) {
            mark(graphics, x + 9, y + 10, OWNED, 0xFF000000 | Panel.GOOD);
        }
        if (row.locked()) {
            mark(graphics, x + 9, y + 1, LOCK, 0xFF000000 | Panel.BAD);
        }
        wished(graphics, row, x, y);
        if (row.key().equals(catalogue.chosen())) {
            outline(graphics, x - 2, y - 2, 20, PICKED);
        } else if (row == rowAt(mouseX, mouseY)) {
            outline(graphics, x - 2, y - 2, 20, 0xFFFFFFFF);
        }
    }

    private static void wished(GuiGraphics graphics, ForgeCatalogue.Row row, int x, int y) {
        if (row.key() instanceof ResourceLocation id && ClientWishes.has(id)) {
            mark(graphics, x + 1, y + 10, WISHED, PICKED);
        }
    }

    private static void outline(GuiGraphics graphics, int x, int y, int size, int color) {
        graphics.fill(x, y, x + size, y + 1, OVER, color);
        graphics.fill(x, y + size - 1, x + size, y + size, OVER, color);
        graphics.fill(x, y, x + 1, y + size, OVER, color);
        graphics.fill(x + size - 1, y, x + size, y + size, OVER, color);
    }

    /** A sign of 6 by 5 on a dark ground. */
    private static void mark(GuiGraphics graphics, int x, int y, int bits, int color) {
        graphics.fill(x - 1, y - 1, x + 7, y + 6, OVER, Panel.WELL);
        for (int i = 0; i < 30; i++) {
            if ((bits >> 29 - i & 1) != 0) {
                graphics.fill(x + i % 6, y + i / 6, x + i % 6 + 1, y + i / 6 + 1, OVER, color);
            }
        }
    }

    /** What to say when nothing is listed. */
    private void empty(GuiGraphics graphics) {
        if (catalogue.rows().isEmpty()) {
            var text = font.split(Component.translatable(catalogue.tab() == ForgeCatalogue.SOCKETS ? "forge.wyverncraft.no_socket" : "forge.wyverncraft.nothing"), LIST_WIDTH - 8);
            for (int i = 0; i < text.size(); i++) {
                graphics.drawString(font, text.get(i), left + BORDER + 4, topPos + LIST_TOP + 4 + 10 * i, Panel.FAINT);
            }
        }
    }

    private void list(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + BORDER, top = topPos + LIST_TOP, bottom = topPos + listBottom();
        graphics.fill(x, top, x + LIST_WIDTH, bottom, Panel.WELL);
        graphics.enableScissor(x, top, x + LIST_WIDTH, bottom);
        List<ForgeCatalogue.Row> rows = catalogue.rows();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            int y = top + i * ROW - listScroll;
            if (y + ROW <= top || y >= bottom) {
                continue;
            }
            boolean chosen = row.key().equals(catalogue.chosen());
            if (chosen || rowAt(mouseX, mouseY) == row) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, chosen ? CHOSEN : HOVERED);
            }
            graphics.renderItem(row.icon(), x + 1, y + 1);
            graphics.renderItemDecorations(font, row.icon(), x + 1, y + 1);
            wished(graphics, row, x + 1, y + 1);
            name(graphics, row.name(), x + 20, y + 5, 9, LIST_WIDTH - 23, row.locked() ? Panel.BAD : row.ready() ? Panel.TEXT : Panel.FAINT);
        }
        graphics.disableScissor();
        Panel.bar(graphics, x + LIST_WIDTH, top, bottom, listScroll, listHeight());
        empty(graphics);
    }

    private void lines(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + SHEET_X, top = topPos + LINES_TOP, bottom = topPos + linesBottom();
        graphics.fill(x, top, x + SHEET_WIDTH, bottom, Panel.WELL);
        graphics.enableScissor(x, top, x + SHEET_WIDTH, bottom);
        int y = top - sheetScroll;
        for (PanelLine line : lines) {
            if (y + line.height() > top && y < bottom) {
                boolean hovered = line.click() != null && line == lineAt(mouseX, mouseY);
                if (line.chosen() || hovered) {
                    graphics.fill(x, y, x + SHEET_WIDTH, y + line.height(), line.chosen() ? CHOSEN : HOVERED);
                }
                line.draw(graphics, font, x, y, SHEET_WIDTH);
            }
            y += line.height();
        }
        graphics.disableScissor();
        Panel.bar(graphics, x + SHEET_WIDTH, top, bottom, sheetScroll, linesHeight());
    }

    /** The wishes, each one a way to its recipe. Dark when it cannot be made yet. */
    private void wishes(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + BORDER, y = topPos + WISHES_Y + more, right = left + WIDTH - BORDER;
        graphics.fill(x, y, right, y + 18, Panel.WELL);
        var wishes = ClientWishes.recipes();
        Component title = Component.translatable(wishes.isEmpty() ? "forge.wyverncraft.no_wish" : "forge.wyverncraft.wishes");
        line(graphics, title, x + 4, y + 5, right - x - 8, wishes.isEmpty() ? Panel.FAINT : Panel.HEADING);
        for (int i = 0; i < Math.min(wishes.size(), wishesShown()); i++) {
            ItemStack icon = wishes.get(i).value().icon();
            int at = wishesX() + i * WISH;
            graphics.renderItem(icon, at, y + 1);
            graphics.renderItemDecorations(font, icon, at, y + 1);
            if (!readyWishes.contains(wishes.get(i).id())) {
                graphics.fill(at, y + 1, at + 16, y + 17, OVER, OUT_OF_REACH);
            }
            if (wishes.get(i) == wishAt(mouseX, mouseY)) {
                outline(graphics, at - 1, y, 18, 0xFFFFFFFF);
            }
        }
        if (wishes.size() > wishesShown()) {
            graphics.drawString(font, "+" + (wishes.size() - wishesShown()), wishesX() + wishesShown() * WISH, y + 5, Panel.FAINT);
        }
    }

    private int wishesX() {
        return left + BORDER + 10 + font.width(Component.translatable("forge.wyverncraft.wishes"));
    }

    /** How many there is room for, with the number of the others. */
    private int wishesShown() {
        return (left + WIDTH - BORDER - 20 - wishesX()) / WISH;
    }

    /** Null when the pointer is elsewhere. */
    private RecipeHolder<ForgeRecipe> wishAt(double mouseX, double mouseY) {
        int x = (int) mouseX - wishesX() + 1;
        var wishes = ClientWishes.recipes();
        return isOver(mouseX, mouseY, BORDER, WISHES_Y + more, WIDTH - 2 * BORDER, 18) && x >= 0 && x / WISH < Math.min(wishes.size(), wishesShown())
                ? wishes.get(x / WISH) : null;
    }

    // The mouse and the keys

    private boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= left + x && mouseX < left + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }

    private int listBottom() {
        return LIST_BOTTOM + more;
    }

    private int linesBottom() {
        return LINES_BOTTOM + more;
    }

    private int listHeight() {
        return catalogue.isGrid() ? CELL_HEIGHT * catalogue.grid().size() + SET * (int) catalogue.grid().stream().map(SetGrid.Line::set).distinct().count()
                : ROW * catalogue.rows().size();
    }

    private int linesHeight() {
        return lines.stream().mapToInt(PanelLine::height).sum();
    }

    private boolean isOverList(double mouseX, double mouseY) {
        return isOver(mouseX, mouseY, BORDER, LIST_TOP, LIST_WIDTH, listBottom() - LIST_TOP);
    }

    private boolean isOverLines(double mouseX, double mouseY) {
        return isOver(mouseX, mouseY, SHEET_X, LINES_TOP, SHEET_WIDTH, linesBottom() - LINES_TOP);
    }

    /** Null when the pointer is elsewhere. */
    private PanelLine lineAt(double mouseX, double mouseY) {
        int y = (int) mouseY - topPos - LINES_TOP + sheetScroll;
        if (isOverLines(mouseX, mouseY)) {
            for (PanelLine line : lines) {
                if (y < line.height()) {
                    return line;
                }
                y -= line.height();
            }
        }
        return null;
    }

    /** Null when the pointer is elsewhere. */
    private ForgeCatalogue.Row rowAt(double mouseX, double mouseY) {
        int y = (int) mouseY - topPos - LIST_TOP + listScroll;
        if (!isOverList(mouseX, mouseY)) {
            return null;
        }
        if (!catalogue.isGrid()) {
            return y / ROW < catalogue.rows().size() ? catalogue.rows().get(y / ROW) : null;
        }
        // The frame around an icon is part of it.
        int x = (int) mouseX - left - BORDER - CELL_X + 2;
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

    /** Null when the pointer is elsewhere. */
    private Page pageAt(double mouseX, double mouseY) {
        int count = hasSide() ? Page.values().length - 1 : Page.values().length;
        return isOver(mouseX, mouseY, SHEET_X, 5, SHEET_WIDTH, 17) ? Page.values()[((int) mouseX - left - SHEET_X) * count / SHEET_WIDTH] : null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < ForgeCatalogue.TABS; i++) {
            if (isOver(mouseX, mouseY, BORDER + i * TAB_STEP, 4, TAB, TAB)) {
                listScroll = 0;
                return click(() -> {}, i);
            }
        }
        var row = rowAt(mouseX, mouseY);
        if (row != null) {
            return click(() -> catalogue.choose(row.key()), catalogue.tab());
        }
        var wished = wishAt(mouseX, mouseY);
        if (wished != null) {
            // Whatever was searched for could hide it.
            search.setValue("");
            return click(() -> catalogue.choose(wished.id()), wished.value().category().ordinal());
        }
        Page clicked = pageAt(mouseX, mouseY);
        if (clicked != null) {
            page = clicked;
            sheetScroll = 0;
        }
        PanelLine line = lineAt(mouseX, mouseY);
        if (line != null && line.click() != null) {
            line.click().run();
        }
        if (clicked != null || line != null && line.click() != null) {
            setFocused(null);
            sound();
            refresh();
            return true;
        }
        if (!search.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            // The buttons too: an inventory answers yes to every click, even on nothing.
            turning = isOverHunter(mouseX, mouseY) && !whole.isMouseOver(mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        turning = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (turning) {
            mannequin.turn(dragX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean click(Runnable what, int tab) {
        catalogue.open(tab);
        what.run();
        setFocused(null);
        sound();
        chosen();
        return true;
    }

    private static void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isOverList(mouseX, mouseY)) {
            listScroll -= (int) (scrollY * (catalogue.isGrid() ? CELL_HEIGHT : ROW));
        } else if (isOverLines(mouseX, mouseY)) {
            sheetScroll -= (int) (scrollY * SCROLL_STEP);
        } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        refresh();
        return true;
    }

    /** While a name is typed, the key of the inventory is only a letter. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) {
            search.keyPressed(key, scan, modifiers);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
