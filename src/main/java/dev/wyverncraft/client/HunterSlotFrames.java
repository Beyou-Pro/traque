package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.HunterSlot;
import dev.wyverncraft.equipment.OldArmour;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.equipment.WaitingSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import static dev.wyverncraft.equipment.WaitingSlot.PANEL_BORDER;
import static dev.wyverncraft.equipment.WaitingSlot.PANEL_X;
import static dev.wyverncraft.equipment.WaitingSlot.PANEL_Y;
import static dev.wyverncraft.equipment.WaitingSlot.SIZE;

/**
 * The frames of our slots, and the panel of the old armour that waits for room. All of it is taken from the screens
 * themselves: resource packs restyle both.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class HunterSlotFrames {
    private static final ResourceLocation CREATIVE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/creative_inventory/tab_inventory.png");
    private static final int COLUMN = SIZE * OldArmour.MOST;
    public static final int PANEL_WIDTH = 2 * PANEL_BORDER + SIZE, PANEL_HEIGHT = 2 * PANEL_BORDER + COLUMN;
    /** Of the picture of the inventory. */
    private static final int WIDTH = 176, HEIGHT = 166;
    /** From here on, both of its sides have nothing drawn near them over the height of a slot. */
    private static final int PLAIN_Y = 60;
    /** Space that the effects need to show their names. */
    private static final int EFFECT_WIDTH = 120;

    /** On the creative screen, the same as the off hand. */
    public static final int CREATIVE_Y = 20;

    private HunterSlotFrames() {}

    /** On the creative screen: the weapon beside the off hand, the two others on the other side of the player. */
    public static int creativeX(Place place) {
        return switch (place) {
            case WEAPON -> 17;
            case BELT -> 127;
            case TALISMAN -> 145;
        };
    }

    private static boolean isWaiting() {
        var player = Minecraft.getInstance().player;
        return player != null && Equipment.of(player).isWaiting();
    }

    /** What the panel takes right of this screen. */
    static int waitingWidth(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen && isWaiting() ? PANEL_WIDTH : 0;
    }

    @SubscribeEvent
    static void onBackground(ContainerScreenEvent.Render.Background event) {
        var screen = event.getContainerScreen();
        if (screen instanceof InventoryScreen) {
            boolean waiting = isWaiting();
            if (waiting) {
                panel(event.getGuiGraphics(), screen.getGuiLeft() + PANEL_X, screen.getGuiTop() + PANEL_Y);
            }
            for (Slot slot : screen.getMenu().slots) {
                if (slot instanceof HunterSlot || waiting && slot instanceof WaitingSlot) {
                    copy(event.getGuiGraphics(), screen, AbstractContainerScreen.INVENTORY_LOCATION, 77, 62, slot.x, slot.y);
                }
            }
        } else if (screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen()) {
            for (Place place : Place.values()) {
                copy(event.getGuiGraphics(), screen, CREATIVE, 35, CREATIVE_Y, creativeX(place), CREATIVE_Y);
            }
        }
    }

    private static void copy(GuiGraphics graphics, AbstractContainerScreen<?> screen, ResourceLocation from,
                             int offHandX, int offHandY, int x, int y) {
        graphics.blit(from, screen.getGuiLeft() + x - 1, screen.getGuiTop() + y - 1, offHandX - 1, offHandY - 1, SIZE, SIZE);
    }

    /** The corners and the edges of the inventory, brought together. The slots cover the middle. */
    private static void panel(GuiGraphics graphics, int x, int y) {
        int half = PANEL_WIDTH / 2, right = WIDTH - half;
        int bottom = y + PANEL_HEIGHT - PANEL_BORDER, side = WIDTH - PANEL_BORDER;
        var from = AbstractContainerScreen.INVENTORY_LOCATION;
        graphics.blit(from, x, y, 0, 0, half, PANEL_BORDER);
        graphics.blit(from, x + half, y, right, 0, half, PANEL_BORDER);
        for (int down = PANEL_BORDER; down < PANEL_BORDER + COLUMN; down += SIZE) {
            graphics.blit(from, x, y + down, 0, PLAIN_Y, PANEL_BORDER, SIZE);
            graphics.blit(from, x + PANEL_WIDTH - PANEL_BORDER, y + down, side, PLAIN_Y, PANEL_BORDER, SIZE);
        }
        graphics.blit(from, x, bottom, 0, HEIGHT - PANEL_BORDER, half, PANEL_BORDER);
        graphics.blit(from, x + half, bottom, right, HEIGHT - PANEL_BORDER, half, PANEL_BORDER);
    }

    /** Whether the border of the panel is there: a click on it must not throw what the cursor carries. */
    public static boolean isOnPanel(double mouseX, double mouseY, int left, int top) {
        double x = mouseX - left - PANEL_X, y = mouseY - top - PANEL_Y;
        return isWaiting() && x >= 0 && x < PANEL_WIDTH && y >= 0 && y < PANEL_HEIGHT;
    }

    /** The effects of the player stand where the panel is. */
    @SubscribeEvent
    static void onEffects(ScreenEvent.RenderInventoryMobEffects event) {
        if (event.getScreen() instanceof InventoryScreen && isWaiting()) {
            event.addHorizontalOffset(PANEL_WIDTH);
            if (event.getAvailableSpace() - PANEL_WIDTH < EFFECT_WIDTH) {
                event.setCompact(true);
            }
        }
    }
}
