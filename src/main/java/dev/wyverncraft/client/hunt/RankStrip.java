package dev.wyverncraft.client.hunt;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.hunt.rules.HunterRank;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/** The hunter rank, right above the inventory. On the creative screen, above its tabs. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class RankStrip {
    private static final int HEIGHT = 24, BORDER = 6, GAP = 1, TABS = 28;
    private static final int BAR = 0xFFE0B040, BAR_LIGHT = 0xFFF3D27E;

    private RankStrip() {}

    @SubscribeEvent
    static void onBackground(ContainerScreenEvent.Render.Background event) {
        var screen = event.getContainerScreen();
        if (screen instanceof InventoryScreen) {
            render(event.getGuiGraphics(), screen.getGuiLeft(), screen.getGuiTop() - GAP - HEIGHT, screen.getXSize());
        } else if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
            render(event.getGuiGraphics(), screen.getGuiLeft(), screen.getGuiTop() - TABS - GAP - HEIGHT, screen.getXSize());
        }
    }

    private static void render(GuiGraphics graphics, int x, int y, int width) {
        var font = Minecraft.getInstance().font;
        long points = ClientHunts.book().points();
        int rank = HunterRank.of(points), from = x + BORDER, to = x + width - BORDER;
        Panel.frame(graphics, x, y, width, HEIGHT);
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.rank", rank), from, y + 5, Panel.HEADING);
        String next = points + " / " + HunterRank.threshold(rank + 1);
        graphics.drawString(font, next, to - font.width(next), y + 5, Panel.FAINT);
        int filled = Math.round((to - from) * HunterRank.progress(points));
        graphics.fill(from, y + 16, to, y + 20, Panel.WELL);
        graphics.fill(from, y + 16, from + filled, y + 20, BAR);
        graphics.fill(from, y + 16, from + filled, y + 17, BAR_LIGHT);
    }

    /** It belongs to the inventory: a click on it must not throw what the cursor carries. */
    public static boolean isOn(InventoryScreen screen, double mouseX, double mouseY) {
        double x = mouseX - screen.getGuiLeft(), y = screen.getGuiTop() - mouseY;
        return x >= 0 && x < screen.getXSize() && y > 0 && y <= GAP + HEIGHT;
    }
}
