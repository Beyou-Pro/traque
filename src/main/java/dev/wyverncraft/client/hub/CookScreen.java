package dev.wyverncraft.client.hub;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.hub.folk.CookMenu;
import dev.wyverncraft.hub.folk.Dish;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/** The dishes, what they do and what they cost. A click orders one, and the server closes the menu. The wheel shows those that do not fit. */
final class CookScreen extends Screen implements MenuAccess<CookMenu> {
    private static final int WIDTH = 236, BORDER = 8, ROWS_TOP = 24, ROW = 42, BELOW = 18, AROUND = 20;
    private static final int LIT = 0xFFE0B040, DARK = 0xFF1C1710, PALE = 0x30FFFFFF, PRICE = 34;

    private final CookMenu menu;
    private List<Dish> dishes = List.of();
    /** How many dishes are shown, and how many are above them. */
    private int rows, scroll;
    private int left, top, tall;

    CookScreen(CookMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public CookMenu getMenu() {
        return menu;
    }

    @Override
    protected void init() {
        dishes = Dish.menu(minecraft.player.registryAccess()).stream().map(Holder::value).toList();
        rows = Mth.clamp((height - AROUND - ROWS_TOP - BELOW) / ROW, 1, Math.max(1, dishes.size()));
        scroll = Mth.clamp(scroll, 0, Math.max(0, dishes.size() - rows));
        tall = ROWS_TOP + ROW * rows + BELOW;
        left = (width - WIDTH) / 2;
        top = (height - tall) / 2;
        for (int i = 0; i < Math.min(rows, dishes.size()); i++) {
            addRenderableWidget(new Line(scroll + i, left + BORDER, top + ROWS_TOP + i * ROW));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int to = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, dishes.size() - rows));
        if (to != scroll) {
            scroll = to;
            rebuildWidgets();
        }
        return true;
    }

    private int emeralds() {
        return minecraft.player.getInventory().countItem(Items.EMERALD);
    }

    private final class Line extends AbstractButton {
        private final int position, price;
        private final ItemStack stack;
        private final Component effect;

        /** @param position in the menu, which is what the server is told */
        private Line(int position, int x, int y) {
            super(x, y, WIDTH - 2 * BORDER, ROW - 3, dishes.get(position).item().getHoverName());
            this.position = position;
            price = dishes.get(position).price();
            stack = dishes.get(position).item();
            List<Component> lines = new ArrayList<>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            effect = lines.isEmpty() ? CommonComponents.EMPTY : Component.literal(lines.getFirst().getString());
        }

        @Override
        public void onPress() {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, position);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            active = emeralds() >= price;
            boolean lit = active && isHoveredOrFocused();
            int x = getX(), y = getY();
            graphics.fill(x, y, x + width, y + height, lit ? LIT : PALE);
            graphics.renderItem(stack, x + 6, y + 11);
            graphics.renderItemDecorations(font, stack, x + 6, y + 11);
            graphics.drawString(font, getMessage(), x + 28, y + 5, lit ? DARK : active ? Panel.TEXT : Panel.FAINT, !lit);
            int line = y + 17;
            for (var part : font.split(effect, width - 28 - PRICE - 6)) {
                graphics.drawString(font, part, x + 28, line, lit ? DARK : Panel.FAINT, !lit);
                line += 10;
            }
            drawPrice(graphics, x + width - PRICE, y + 11, price, lit ? DARK : active ? Panel.TEXT : Panel.BAD, !lit);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private void drawPrice(GuiGraphics graphics, int x, int y, int count, int colour, boolean shadow) {
        graphics.drawString(font, String.valueOf(count), x + 12 - font.width(String.valueOf(count)), y + 5, colour, shadow);
        graphics.renderItem(new ItemStack(Items.EMERALD), x + 14, y);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Panel.frame(graphics, left, top, WIDTH, tall);
        graphics.drawString(font, title, left + BORDER, top + 9, Panel.HEADING);
        graphics.drawString(font, Component.translatable("cook.wyverncraft.purse", emeralds()), left + BORDER, top + tall - 14, Panel.FAINT);
        int from = top + ROWS_TOP;
        Panel.bar(graphics, left + WIDTH - 3, from, from + rows * ROW, scroll * ROW, dishes.size() * ROW);
    }

    // What the screens of the game do with their menu

    @Override
    public void tick() {
        if (!minecraft.player.isAlive() || minecraft.player.isRemoved()) {
            minecraft.player.closeContainer();
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.player.closeContainer();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
