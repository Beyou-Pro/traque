package dev.wyverncraft.client.hub;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.hub.folk.CookMenu;
import dev.wyverncraft.hub.folk.Kitchen;
import dev.wyverncraft.hub.folk.rules.Dish;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/** Three dishes, what they do and what they cost. A click orders one, and the server closes the menu. */
final class CookScreen extends Screen implements MenuAccess<CookMenu> {
    private static final int WIDTH = 236, BORDER = 8, ROWS_TOP = 24, ROW = 42, HEIGHT = ROWS_TOP + ROW * Dish.values().length + 18;
    private static final int LIT = 0xFFE0B040, DARK = 0xFF1C1710, PALE = 0x30FFFFFF, PRICE = 34;

    private final CookMenu menu;
    private int left, top;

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
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        for (Dish dish : Dish.values()) {
            addRenderableWidget(new Line(dish, left + BORDER, top + ROWS_TOP + dish.ordinal() * ROW));
        }
    }

    private int emeralds() {
        return minecraft.player.getInventory().countItem(Items.EMERALD);
    }

    private final class Line extends AbstractButton {
        private final Dish dish;
        private final ItemStack stack;
        private final Component effect;

        private Line(Dish dish, int x, int y) {
            super(x, y, WIDTH - 2 * BORDER, ROW - 3, Kitchen.dish(dish).getHoverName());
            this.dish = dish;
            stack = Kitchen.dish(dish);
            List<Component> lines = new ArrayList<>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            effect = Component.literal(lines.getFirst().getString());
        }

        @Override
        public void onPress() {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, dish.ordinal());
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            active = emeralds() >= dish.price;
            boolean lit = active && isHoveredOrFocused();
            int x = getX(), y = getY();
            graphics.fill(x, y, x + width, y + height, lit ? LIT : PALE);
            graphics.renderItem(stack, x + 6, y + 11);
            graphics.drawString(font, getMessage(), x + 28, y + 5, lit ? DARK : active ? Panel.TEXT : Panel.FAINT, !lit);
            int line = y + 17;
            for (var part : font.split(effect, width - 28 - PRICE - 6)) {
                graphics.drawString(font, part, x + 28, line, lit ? DARK : Panel.FAINT, !lit);
                line += 10;
            }
            price(graphics, x + width - PRICE, y + 11, dish.price, lit ? DARK : active ? Panel.TEXT : Panel.BAD, !lit);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private void price(GuiGraphics graphics, int x, int y, int count, int colour, boolean shadow) {
        graphics.drawString(font, String.valueOf(count), x + 12 - font.width(String.valueOf(count)), y + 5, colour, shadow);
        graphics.renderItem(new ItemStack(Items.EMERALD), x + 14, y);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Panel.frame(graphics, left, top, WIDTH, HEIGHT);
        graphics.drawString(font, title, left + BORDER, top + 9, Panel.HEADING);
        graphics.drawString(font, Component.translatable("cook.wyverncraft.purse", emeralds()), left + BORDER, top + HEIGHT - 14, Panel.FAINT);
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
