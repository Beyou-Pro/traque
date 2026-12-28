package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.HunterStatus;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.PanelLine;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.forge.ForgeAnswer;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeStatus;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The catalogue on the left, what is chosen on the right, and at the bottom the wishlist. Beside them the hunter tries on what is
 * chosen. It fits in the smallest window of the game, 320 by 240: there, the hunter is on a page of the right side.
 */
public final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int WIDTH = 308, HEIGHT = 220, BORDER = 6;
    /** What a larger window adds: room for the hunter on the left, and longer lists. */
    private static final int HUNTER_WIDTH = 110, SIDE = HUNTER_WIDTH + BORDER, MOST_MORE = 80, AROUND = 20;
    private static final int TAB = 20, TAB_STEP = 22;
    private static final int LIST_WIDTH = 130, LIST_TOP = 65, LIST_BOTTOM = 191;
    private static final int ICON = 18, SHEET_X = 142, SHEET_WIDTH = 160, SHEET_TOP = 28, SHEET_BOTTOM = 168;
    /** Under the name, above the line that says what is wrong. */
    private static final int LINES_TOP = SHEET_TOP + 23, LINES_BOTTOM = SHEET_BOTTOM - 12;
    private static final int BUTTON_Y = 171, WISHES_Y = 196, WISHES_HEIGHT = 18;
    private static final int DONE_TICKS = 40;

    /** What the right side says. The last one is only there when the hunter has no room of their own. */
    private enum Page { SHEET, SKILLS, STATUS, LOOK }

    final ForgeCatalogue catalogue = new ForgeCatalogue(this);
    private final ForgeSheet sheet = new ForgeSheet(this);
    private EditBox search;
    private Checkbox ready;
    private Button work, wish;
    /** Left of the catalogue, and how much taller than the smallest window this one is. */
    private int left, more;
    private Page page = Page.SHEET;
    /** Made again for each size of the window. */
    private CatalogueView list;
    private SheetView lines;
    private WishBanner wishes;
    private FittingRoom room;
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
        list = new CatalogueView(catalogue, font, new ScreenRectangle(left + BORDER, topPos + LIST_TOP, LIST_WIDTH, LIST_BOTTOM + more - LIST_TOP), list);
        lines = new SheetView(font, new ScreenRectangle(left + SHEET_X, topPos + LINES_TOP, SHEET_WIDTH, linesBottom() - LINES_TOP), lines);
        wishes = new WishBanner(font, new ScreenRectangle(left + BORDER, topPos + WISHES_Y + more, WIDTH - 2 * BORDER, WISHES_HEIGHT));
        if (room == null) {
            room = new FittingRoom(minecraft.player, catalogue);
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
        addRenderableWidget(room.place(side ? new ScreenRectangle(leftPos + BORDER, topPos + BORDER, HUNTER_WIDTH, HEIGHT + more - 2 * BORDER)
                : new ScreenRectangle(left + SHEET_X, topPos + LINES_TOP, SHEET_WIDTH, linesBottom() - LINES_TOP), this::refresh));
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
        boolean changed = catalogue.refresh();
        list.clamp();
        wishes.refresh(catalogue, changed);
        sheet.refresh();
        ready.visible = catalogue.tab() != ForgeTab.SOCKETS;
        room.tryOn(sheet.made(), isHunterShown());
        lines.show(switch (page) {
            case SHEET -> sheet.lines();
            case SKILLS -> compared(HunterStatus.skills(minecraft.player, room.mannequin));
            case STATUS -> compared(HunterStatus.status(minecraft.player, room.mannequin));
            case LOOK -> List.of();
        });
        work.setMessage(sheet.verb());
        work.active = !waiting && sheet.canWork();
        var recipe = catalogue.recipe();
        boolean wished = recipe != null && ClientWishes.has(recipe.id());
        wish.active = recipe != null;
        wish.setMessage(Component.translatable(wished ? "forge.wyverncraft.unwish" : "forge.wyverncraft.wish"));
        wish.setTooltip(Tooltip.create(Component.translatable(wished ? "forge.wyverncraft.unwish.help" : "forge.wyverncraft.wish.help")));
    }

    private boolean hasSide() {
        return imageWidth > WIDTH;
    }

    private boolean isHunterShown() {
        return hasSide() || page == Page.LOOK;
    }

    /** Under a line that says with what. */
    private List<PanelLine> compared(List<PanelLine> effects) {
        List<PanelLine> all = new ArrayList<>();
        all.add(new PanelLine.Text(ItemStack.EMPTY, font.split(room.worn(), SHEET_WIDTH - PanelLine.MARGIN - 2), 2, Panel.HEADING, false, null));
        all.addAll(effects);
        if (effects.isEmpty()) {
            all.add(new PanelLine.Text(ItemStack.EMPTY, font.split(Component.translatable("skills.wyverncraft.none"), SHEET_WIDTH - PanelLine.MARGIN - 2), 2,
                    Panel.FAINT, false, null));
        }
        return all;
    }

    void chosen() {
        lines.backToTop();
        done = 0;
        refusal = ForgeOutcome.DONE;
        refresh();
    }

    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        ForgeTab tab = tabAt(mouseX, mouseY);
        if (tab != null) {
            graphics.renderTooltip(font, tab.title(), mouseX, mouseY);
        }
        ForgeCatalogue.Row row = list.at(mouseX, mouseY);
        PanelLine line = lines.at(mouseX, mouseY);
        var wished = wishes.at(mouseX, mouseY);
        ItemStack under = wished != null ? wished.value().icon() : row != null && (catalogue.tab().isGrid || mouseX < left + BORDER + CatalogueView.ROW) ? row.icon()
                : line != null && mouseX < left + SHEET_X + ICON ? line.icon()
                : isOver(mouseX, mouseY, SHEET_X, SHEET_TOP, ICON, 20) ? sheet.titleIcon() : ItemStack.EMPTY;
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
        for (ForgeTab tab : ForgeTab.values()) {
            int x = left + BORDER + tab.ordinal() * TAB_STEP, y = topPos + 4;
            boolean open = tab == catalogue.tab();
            graphics.fill(x, y, x + TAB, y + TAB, open ? Panel.EDGE : Panel.WELL);
            graphics.fill(x + 1, y + 1, x + TAB - 1, y + TAB - 1, open ? ForgeMarks.CHOSEN : tab == tabAt(mouseX, mouseY) ? ForgeMarks.HOVERED : Panel.WELL);
            graphics.renderItem(tab.icon(), x + 2, y + 2);
        }
        pages(graphics, mouseX, mouseY);
        list.draw(graphics, mouseX, mouseY);
        if (page != Page.LOOK) {
            lines.draw(graphics, mouseX, mouseY);
        }
        room.draw(graphics);
        wishes.draw(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(left - leftPos, 0, 0);
        if (catalogue.tab() == ForgeTab.SOCKETS) {
            ForgeMarks.line(graphics, font, Component.translatable("forge.wyverncraft.sockets_help"), BORDER + 2, 51, LIST_WIDTH - 2, Panel.FAINT);
        }
        ItemStack icon = sheet.titleIcon();
        if (!icon.isEmpty()) {
            graphics.renderItem(icon, SHEET_X + 1, SHEET_TOP + 1);
            graphics.renderItemDecorations(font, icon, SHEET_X + 1, SHEET_TOP + 1);
            ForgeMarks.name(graphics, font, sheet.title(), SHEET_X + 21, SHEET_TOP + 5, 10, SHEET_WIDTH - 22, Panel.TEXT);
        }
        ForgeMarks.line(graphics, font, message(), SHEET_X, linesBottom() + 2, SHEET_WIDTH, done > 0 ? Panel.GOOD : Panel.BAD);
        graphics.pose().popPose();
    }

    /** What keeps the order from being carried out, or that it was. */
    private Component message() {
        ForgeOutcome outcome = done > 0 ? ForgeOutcome.DONE : refusal != ForgeOutcome.DONE && sheet.canWork() ? refusal : sheet.outcome();
        return outcome == null || outcome == ForgeOutcome.DONE && done == 0 ? Component.empty() : Component.translatable("forge.wyverncraft.outcome." + Names.of(outcome));
    }

    private void pages(GuiGraphics graphics, int mouseX, int mouseY) {
        int count = hasSide() ? Page.values().length - 1 : Page.values().length;
        for (int i = 0; i < count; i++) {
            int x = left + SHEET_X + SHEET_WIDTH * i / count, right = left + SHEET_X + SHEET_WIDTH * (i + 1) / count - 1, y = topPos + 5;
            boolean open = page.ordinal() == i;
            graphics.fill(x, y, right, y + 17, open ? ForgeMarks.CHOSEN : pageAt(mouseX, mouseY) == Page.values()[i] ? ForgeMarks.HOVERED : Panel.WELL);
            if (open) {
                graphics.fill(x, y + 16, right, y + 17, ForgeMarks.PICKED);
            }
            graphics.drawCenteredString(font, Component.translatable("forge.wyverncraft.page." + Names.of(Page.values()[i])), (x + right) / 2, y + 5, open ? Panel.TEXT : Panel.FAINT);
        }
    }

    // The mouse and the keys

    private boolean isOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= left + x && mouseX < left + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }

    private int linesBottom() {
        return LINES_BOTTOM + more;
    }

    /** Null when the pointer is elsewhere. */
    private ForgeTab tabAt(double mouseX, double mouseY) {
        for (ForgeTab tab : ForgeTab.values()) {
            if (isOver(mouseX, mouseY, BORDER + tab.ordinal() * TAB_STEP, 4, TAB, TAB)) {
                return tab;
            }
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
        ForgeTab tab = tabAt(mouseX, mouseY);
        if (tab != null) {
            list.backToTop();
            return click(() -> {}, tab);
        }
        var row = list.at(mouseX, mouseY);
        if (row != null) {
            return click(() -> catalogue.choose(row.key()), catalogue.tab());
        }
        var wished = wishes.at(mouseX, mouseY);
        if (wished != null) {
            // Whatever was searched for could hide it.
            search.setValue("");
            return click(() -> catalogue.choose(wished.id()), ForgeTab.of(wished.value().category()));
        }
        Page clicked = pageAt(mouseX, mouseY);
        if (clicked != null) {
            page = clicked;
            lines.backToTop();
        }
        PanelLine line = lines.at(mouseX, mouseY);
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
            room.press(mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        room.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return room.drag(dragX) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean click(Runnable what, ForgeTab tab) {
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
        if (list.isOver(mouseX, mouseY)) {
            list.scroll(scrollY);
        } else if (lines.isOver(mouseX, mouseY)) {
            lines.scroll(scrollY);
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
