package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.WeaponSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/** The frame of the weapon slot. It is the one of the off hand, taken from the screen itself: resource packs restyle both. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class WeaponSlotFrame {
    /** Across the player picture from the off hand slot. */
    public static final int CREATIVE_X = 127, CREATIVE_Y = 20;
    private static final ResourceLocation CREATIVE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/creative_inventory/tab_inventory.png");
    private static final int SIZE = 18;

    private WeaponSlotFrame() {}

    @SubscribeEvent
    static void onBackground(ContainerScreenEvent.Render.Background event) {
        var screen = event.getContainerScreen();
        if (screen instanceof InventoryScreen) {
            copy(event.getGuiGraphics(), screen, AbstractContainerScreen.INVENTORY_LOCATION, 77, 62, WeaponSlot.X, WeaponSlot.Y);
        } else if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
            copy(event.getGuiGraphics(), screen, CREATIVE, 35, 20, CREATIVE_X, CREATIVE_Y);
        }
    }

    private static void copy(GuiGraphics graphics, AbstractContainerScreen<?> screen, ResourceLocation from,
                             int offHandX, int offHandY, int x, int y) {
        graphics.blit(from, screen.getGuiLeft() + x - 1, screen.getGuiTop() + y - 1, offHandX - 1, offHandY - 1, SIZE, SIZE);
    }
}
