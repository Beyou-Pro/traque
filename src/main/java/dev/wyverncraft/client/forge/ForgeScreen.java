package dev.wyverncraft.client.forge;

import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.ForgeAnswer;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeStatus;
import dev.wyverncraft.forge.ForgeWork;
import dev.wyverncraft.forge.PinRequest;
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
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The catalogue on the left, the sheet of what is chosen on the right, and at the bottom the recipe that the player follows.
 * It fits in the smallest window of the game, 320 by 240.
 */
public final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int WIDTH = 308, HEIGHT = 220, BORDER = 6;
    private static final int TAB = 20, TAB_STEP = 22;
    private static final int LIST_WIDTH = 130, LIST_TOP = 65, LIST_BOTTOM = 191, ROW = 18;
    private static final int SHEET_X = 142, SHEET_WIDTH = 160, SHEET_TOP = 28, SHEET_BOTTOM = 168;
    /** Under the name, above the line that says what is wrong. */
    private static final int LINES_TOP = SHEET_TOP + 23, LINES_BOTTOM = SHEET_BOTTOM - 12;
    private static final int BUTTON_Y = 171, PINNED_Y = 196;
    private static final int SCROLL_STEP = 12, DONE_TICKS = 40;

    private static final int BACK = 0xFF2A2522, EDGE = 0xFF8A6E4B, WELL = 0xFF191614, CHOSEN = 0xFF5A4630, HOVERED = 0xFF3A322B, BAR = 0xFF8A7A66;
    static final int TEXT = 0xF0E6D8, FAINT = 0x9A8F82, GOOD = 0x7FC97A, BAD = 0xE07A6A, HEADING = 0xD9A860;

    final ForgeCatalogue catalogue = new ForgeCatalogue(this);
    private final ForgeSheet sheet = new ForgeSheet(this);
    private EditBox search;
    private Checkbox ready;
    private Button work, pin;
    private int listScroll, sheetScroll;
    Optional<ResourceLocation> pinned = Optional.empty();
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
        super.init();
        String text = search == null ? "" : search.getValue();
        boolean onlyReady = ready != null && ready.selected();
        search = addRenderableWidget(new EditBox(font, leftPos + BORDER + 1, topPos + 29, LIST_WIDTH - 2, 14, Component.translatable("forge.wyverncraft.search")));
        search.setHint(Component.translatable("forge.wyverncraft.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setMaxLength(50);
        search.setValue(text);
        search.setResponder(value -> {
            refresh();
            catalogue.chooseShown();
            chosen();
        });
        ready = addRenderableWidget(Checkbox.builder(Component.translatable("forge.wyverncraft.ready"), font).pos(leftPos + BORDER, topPos + 46)
                .maxWidth(LIST_WIDTH - 20).selected(onlyReady).onValueChange((box, value) -> refresh()).build());
        work = addRenderableWidget(Button.builder(Component.empty(), button -> sheet.confirm()).bounds(leftPos + SHEET_X, topPos + BUTTON_Y, 96, 20).build());
        pin = addRenderableWidget(Button.builder(Component.empty(), button -> togglePin()).bounds(leftPos + SHEET_X + 100, topPos + BUTTON_Y, 60, 20).build());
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
            screen.pinned = message.pinned();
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

    private void togglePin() {
        var recipe = catalogue.recipe();
        if (recipe != null) {
            var wanted = pinned.equals(Optional.of(recipe.id())) ? Optional.<ResourceLocation>empty() : Optional.of(recipe.id());
            PacketDistributor.sendToServer(new PinRequest(menu.containerId, wanted));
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
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, catalogue.rows().size() * ROW - (LIST_BOTTOM - LIST_TOP)));
        sheetScroll = Mth.clamp(sheetScroll, 0, Math.max(0, sheet.height() - (LINES_BOTTOM - LINES_TOP)));
        work.setMessage(sheet.verb());
        work.active = !waiting && sheet.canWork();
        var recipe = catalogue.recipe();
        pin.active = recipe != null;
        pin.setMessage(Component.translatable(recipe != null && pinned.equals(Optional.of(recipe.id())) ? "forge.wyverncraft.unpin" : "forge.wyverncraft.pin"));
        pin.setTooltip(Tooltip.create(Component.translatable("forge.wyverncraft.pin_help")));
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
        ItemStack under = isOverList(mouseX, mouseY) && mouseX < leftPos + BORDER + ROW && rowAt(mouseY) != null ? rowAt(mouseY).icon()
                : isOverLines(mouseX, mouseY) && mouseX < leftPos + SHEET_X + ROW ? sheet.icon(lineY(mouseY))
                : isOver(mouseX, mouseY, SHEET_X, SHEET_TOP, ROW, 20) ? sheet.titleIcon() : ItemStack.EMPTY;
        if (!under.isEmpty()) {
            graphics.renderTooltip(font, under, mouseX, mouseY);
        } else if (isOver(mouseX, mouseY, SHEET_X, LINES_BOTTOM, SHEET_WIDTH, 11) && font.width(message()) > SHEET_WIDTH) {
            graphics.renderTooltip(font, font.split(message(), SHEET_WIDTH), DefaultTooltipPositioner.INSTANCE, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, EDGE);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + WIDTH - 1, topPos + HEIGHT - 1, BACK);
        for (int i = 0; i < ForgeCatalogue.TABS; i++) {
            int x = leftPos + BORDER + i * TAB_STEP, y = topPos + 4;
            graphics.fill(x, y, x + TAB, y + TAB, i == catalogue.tab() ? EDGE : WELL);
            graphics.fill(x + 1, y + 1, x + TAB - 1, y + TAB - 1, i == catalogue.tab() ? CHOSEN : isOver(mouseX, mouseY, BORDER + i * TAB_STEP, 4, TAB, TAB) ? HOVERED : WELL);
            graphics.renderItem(ForgeCatalogue.icon(i), x + 2, y + 2);
        }
        list(graphics, mouseX, mouseY);
        lines(graphics, mouseX, mouseY);
        followed(graphics);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        line(graphics, ForgeCatalogue.name(catalogue.tab()), SHEET_X, 10, SHEET_WIDTH, HEADING);
        if (catalogue.tab() == ForgeCatalogue.SOCKETS) {
            line(graphics, Component.translatable("forge.wyverncraft.sockets_help"), BORDER + 2, 51, LIST_WIDTH - 2, FAINT);
        }
        ItemStack icon = sheet.titleIcon();
        if (!icon.isEmpty()) {
            graphics.renderItem(icon, SHEET_X + 1, SHEET_TOP + 1);
            graphics.renderItemDecorations(font, icon, SHEET_X + 1, SHEET_TOP + 1);
            name(graphics, sheet.title(), SHEET_X + 21, SHEET_TOP + 5, 10, SHEET_WIDTH - 22, TEXT);
        }
        line(graphics, message(), SHEET_X, LINES_BOTTOM + 2, SHEET_WIDTH, done > 0 ? GOOD : BAD);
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

    private void list(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + BORDER, top = topPos + LIST_TOP, bottom = topPos + LIST_BOTTOM;
        graphics.fill(x, top, x + LIST_WIDTH, bottom, WELL);
        graphics.enableScissor(x, top, x + LIST_WIDTH, bottom);
        List<ForgeCatalogue.Row> rows = catalogue.rows();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            int y = top + i * ROW - listScroll;
            if (y + ROW <= top || y >= bottom) {
                continue;
            }
            boolean chosen = row.key().equals(catalogue.chosen());
            if (chosen || isOverList(mouseX, mouseY) && rowAt(mouseY) == row) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, chosen ? CHOSEN : HOVERED);
            }
            graphics.renderItem(row.icon(), x + 1, y + 1);
            graphics.renderItemDecorations(font, row.icon(), x + 1, y + 1);
            name(graphics, row.name(), x + 20, y + 5, 9, LIST_WIDTH - 23, row.locked() ? BAD : row.ready() ? TEXT : FAINT);
        }
        graphics.disableScissor();
        bar(graphics, x + LIST_WIDTH, top, bottom, listScroll, rows.size() * ROW);
        if (rows.isEmpty()) {
            var text = font.split(Component.translatable(catalogue.tab() == ForgeCatalogue.SOCKETS ? "forge.wyverncraft.no_socket" : "forge.wyverncraft.nothing"), LIST_WIDTH - 8);
            for (int i = 0; i < text.size(); i++) {
                graphics.drawString(font, text.get(i), x + 4, top + 4 + 10 * i, FAINT);
            }
        }
    }

    private void lines(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + SHEET_X, top = topPos + LINES_TOP, bottom = topPos + LINES_BOTTOM;
        graphics.fill(x, top, x + SHEET_WIDTH, bottom, WELL);
        graphics.enableScissor(x, top, x + SHEET_WIDTH, bottom);
        int y = top - sheetScroll;
        for (ForgeSheet.Line line : sheet.lines()) {
            if (y + line.height() > top && y < bottom) {
                boolean hovered = line.click() != null && isOverLines(mouseX, mouseY) && mouseY >= y && mouseY < y + line.height();
                if (line.chosen() || hovered) {
                    graphics.fill(x, y, x + SHEET_WIDTH, y + line.height(), line.chosen() ? CHOSEN : HOVERED);
                }
                if (!line.icon().isEmpty()) {
                    graphics.renderItem(line.icon(), x + 1, y);
                }
                int up = line.icon().isEmpty() ? 1 : 4;
                for (int i = 0; i < line.text().size(); i++) {
                    graphics.drawString(font, line.text().get(i), x + line.indent(), y + up + 10 * i, line.color());
                }
            }
            y += line.height();
        }
        graphics.disableScissor();
        bar(graphics, x + SHEET_WIDTH, top, bottom, sheetScroll, sheet.height());
    }

    private static void bar(GuiGraphics graphics, int right, int top, int bottom, int scroll, int length) {
        int seen = bottom - top;
        if (length > seen) {
            int from = top + seen * scroll / length;
            graphics.fill(right - 2, from, right, Math.min(bottom, from + Math.max(8, seen * seen / length)), BAR);
        }
    }

    /** The recipe that is followed, and how far its materials are. */
    private void followed(GuiGraphics graphics) {
        int x = leftPos + BORDER, y = topPos + PINNED_Y, right = leftPos + WIDTH - BORDER;
        graphics.fill(x, y, right, y + 18, WELL);
        ForgeRecipe recipe = pinned.map(catalogue::find).orElse(null);
        if (recipe == null) {
            line(graphics, Component.translatable("forge.wyverncraft.nothing_pinned"), x + 4, y + 5, right - x - 8, FAINT);
            return;
        }
        graphics.renderItem(recipe.icon(), x + 1, y + 1);
        x += 20;
        if (recipe.ingredients().isEmpty()) {
            line(graphics, ForgeCatalogue.name(recipe), x, y + 5, right - x, TEXT);
        }
        var inventory = menu.materials(-1);
        var reserved = ForgeWork.reserve(inventory, recipe.ingredients());
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            var cost = recipe.ingredients().get(i);
            int missing = reserved.missing(i);
            String count = cost.count() - missing + "/" + cost.count();
            if (x + 18 + font.width(count) > right) {
                graphics.drawString(font, "...", right - 8, y + 5, FAINT);
                return;
            }
            graphics.renderItem(ForgeSheet.shown(cost.ingredient()), x, y + 1);
            graphics.drawString(font, count, x + 18, y + 5, missing == 0 ? GOOD : BAD);
            x += 24 + font.width(count);
        }
    }

    // The mouse and the keys

    private boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }

    private boolean isOverList(double mouseX, double mouseY) {
        return isOver(mouseX, mouseY, BORDER, LIST_TOP, LIST_WIDTH, LIST_BOTTOM - LIST_TOP);
    }

    private boolean isOverLines(double mouseX, double mouseY) {
        return isOver(mouseX, mouseY, SHEET_X, LINES_TOP, SHEET_WIDTH, LINES_BOTTOM - LINES_TOP);
    }

    /** Height in the sheet, scrolled. */
    private int lineY(double mouseY) {
        return (int) mouseY - topPos - LINES_TOP + sheetScroll;
    }

    private ForgeCatalogue.Row rowAt(double mouseY) {
        int row = ((int) mouseY - topPos - LIST_TOP + listScroll) / ROW;
        return row >= 0 && row < catalogue.rows().size() ? catalogue.rows().get(row) : null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < ForgeCatalogue.TABS; i++) {
            if (isOver(mouseX, mouseY, BORDER + i * TAB_STEP, 4, TAB, TAB)) {
                listScroll = 0;
                return click(() -> {}, i);
            }
        }
        var row = isOverList(mouseX, mouseY) ? rowAt(mouseY) : null;
        if (row != null) {
            return click(() -> catalogue.choose(row.key()), catalogue.tab());
        }
        Runnable line = isOverLines(mouseX, mouseY) ? sheet.click(lineY(mouseY)) : null;
        if (line != null) {
            line.run();
            setFocused(null);
            sound();
            refresh();
            return true;
        }
        if (!search.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
            listScroll -= (int) (scrollY * ROW);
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
