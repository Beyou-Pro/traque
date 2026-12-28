package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.client.rules.PanelRoom;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What the hunter wears and what it is worth, beside the inventory: on the left the equipment or its skills, on the right the status. With
 * room on one side only, the status is one more page there. See {@link PanelRoom}.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class InventoryPanels {
    private static final int BORDER = 4, TITLE = 16, SCROLL_STEP = 12, HOVERED = 0xFF3A322B, CHOSEN = 0xFF5A4630, PICKED = 0xFFF2D98A;
    /** Above the inventory: the strip of the rank, and the tabs of the creative screen. */
    private static final int RANK = 25, TABS = 28;
    /** What the game needs for the effects of the player: their icons, or their names too. */
    private static final int EFFECT_ICONS = 34, EFFECT_NAMES = 120;

    private enum Page {
        GEAR("inventory.wyverncraft.page.gear"), SKILLS("forge.wyverncraft.page.skills"), STATUS("forge.wyverncraft.page.status");

        private final Component title;

        Page(String title) {
            this.title = Component.translatable(title);
        }
    }

    /** Kept until the game stops: the inventory opens where it was left. */
    private static Page page = Page.GEAR;
    /** Null while there is nothing beside the inventory. */
    @Nullable
    private static View left, right;
    /** Of the left panel, and of the right one. */
    private static final int[] scrolls = new int[2];

    private InventoryPanels() {}

    /** @param pages to choose from, or the only one */
    private record View(int side, int x, int y, int width, int height, List<Page> pages, Page shown, List<PanelLine> lines) {
        private boolean has(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        private int top() {
            return y + BORDER + TITLE;
        }

        private int bottom() {
            return y + height - BORDER;
        }

        private int scroll() {
            return Mth.clamp(scrolls[side], 0, Math.max(0, length(lines) - (bottom() - top())));
        }

        /** Null when the pointer is elsewhere. */
        @Nullable
        private Page pageAt(double mouseX, double mouseY) {
            if (pages.size() > 1 && has(mouseX, mouseY) && mouseY < top() - 2) {
                for (Page one : pages) {
                    if (mouseX >= tab(one) && mouseX < tab(one) + tabWidth(one)) {
                        return one;
                    }
                }
            }
            return null;
        }

        /** The longer its name, the wider it is. */
        private int tabWidth(Page one) {
            var font = Minecraft.getInstance().font;
            int free = width - 2 * BORDER - pages.stream().mapToInt(other -> font.width(other.title)).sum() - (pages.size() - 1);
            return font.width(one.title) + free / pages.size();
        }

        private int tab(Page one) {
            int from = x + BORDER;
            for (Page before : pages.subList(0, pages.indexOf(one))) {
                from += tabWidth(before) + 1;
            }
            return from;
        }

        /** Null when the pointer is elsewhere. */
        @Nullable
        private PanelLine lineAt(double mouseX, double mouseY) {
            if (has(mouseX, mouseY) && mouseY >= top() && mouseY < bottom()) {
                int down = (int) mouseY - top() + scroll();
                for (PanelLine line : lines) {
                    if (down < line.height()) {
                        return line;
                    }
                    down -= line.height();
                }
            }
            return null;
        }
    }

    private static int length(List<PanelLine> lines) {
        return lines.stream().mapToInt(PanelLine::height).sum();
    }

    // Where they are

    private static boolean belongsTo(Screen screen) {
        return screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen creative && creative.isInventoryOpen();
    }

    /** Made again for each picture: the recipe book, the effects and the equipment change while the inventory is open. */
    private static void place(AbstractContainerScreen<?> screen, LocalPlayer player) {
        left = right = null;
        if (!belongsTo(screen)) {
            return;
        }
        boolean book = screen instanceof InventoryScreen inventory && inventory.getRecipeBookComponent().isVisible();
        int end = screen.getGuiLeft() + screen.getXSize() + HunterSlotFrames.waitingWidth(screen);
        var room = PanelRoom.of(book ? 0 : screen.getGuiLeft(), screen.width - end - (player.getActiveEffects().isEmpty() ? 0 : EFFECT_ICONS));
        if (room.none()) {
            return;
        }
        int tabs = screen instanceof CreativeModeInventoryScreen ? TABS : 0;
        int top = Math.max(PanelRoom.GAP, screen.getGuiTop() - tabs - RANK), bottom = screen.getGuiTop() + screen.getYSize() + tabs;
        var gear = gear(player);
        var status = new ArrayList<>(HunterStatus.vitals(player));
        status.addAll(HunterStatus.status(player, player));
        // As tall as the inventory, or a little more when that shows everything.
        int needed = Math.max(length(gear), length(status)) + 2 * BORDER + TITLE;
        int height = Math.min(Math.max(bottom - top, needed), screen.height - PanelRoom.GAP - top);
        var pages = room.both() ? List.of(Page.GEAR, Page.SKILLS) : List.of(Page.values());
        Page shown = pages.contains(page) ? page : Page.GEAR;
        var lines = switch (shown) {
            case GEAR -> gear;
            case SKILLS -> skills(player);
            case STATUS -> status;
        };
        if (room.left() > 0) {
            left = new View(0, screen.getGuiLeft() - PanelRoom.GAP - room.left(), top, room.left(), height, pages, shown, lines);
        }
        if (room.right() > 0) {
            right = new View(1, end + PanelRoom.GAP, top, room.right(), height, room.both() ? List.of(Page.STATUS) : pages,
                    room.both() ? Page.STATUS : shown, room.both() ? status : lines);
        }
    }

    // What they say

    private static List<PanelLine> gear(LocalPlayer player) {
        var mine = Equipment.of(player);
        List<PanelLine> lines = new ArrayList<>(List.of(
                new Gear("weapon", mine.get(Place.WEAPON), null),
                new Gear("head", player.getItemBySlot(EquipmentSlot.HEAD), EquipmentSlot.HEAD),
                new Gear("chest", player.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST),
                new Gear("belt", mine.get(Place.BELT), null),
                new Gear("legs", player.getItemBySlot(EquipmentSlot.LEGS), EquipmentSlot.LEGS),
                new Gear("feet", player.getItemBySlot(EquipmentSlot.FEET), EquipmentSlot.FEET),
                new Gear("talisman", mine.get(Place.TALISMAN), null)));
        var sets = EquipmentTooltip.sets(Armour.worn(player), Armour.catalogue(player.registryAccess()));
        if (!sets.isEmpty()) {
            lines.add(text(Component.translatable("inventory.wyverncraft.sets"), 2, Panel.HEADING));
            sets.forEach(line -> lines.add(text(line, 6, Panel.TEXT)));
        }
        return lines;
    }

    private static List<PanelLine> skills(LocalPlayer player) {
        var lines = HunterStatus.skills(player, player);
        return lines.isEmpty() ? List.of(text(Component.translatable("skills.wyverncraft.none"), 2, Panel.FAINT)) : lines;
    }

    private static PanelLine text(Component text, int indent, int color) {
        var split = Minecraft.getInstance().font.split(text, PanelRoom.LEAST - 2 * BORDER - PanelLine.MARGIN - indent);
        return new PanelLine.Text(ItemStack.EMPTY, split, indent, color, false, null);
    }

    /** What is worn in one place, with a square for each socket: full, or only its outline. */
    private record Gear(String place, ItemStack icon, @Nullable EquipmentSlot slot) implements PanelLine {
        private static final int INDENT = 22, SOCKET = 5, COLOR = 0xFF8FB8C9;

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics graphics, Font font, int x, int y, int width) {
            if (icon.isEmpty()) {
                graphics.renderOutline(x + 2, y + 3, 16, 16, HOVERED);
                graphics.drawString(font, Component.translatable("inventory.wyverncraft." + place), x + INDENT, y + 7, Panel.FAINT);
                return;
            }
            graphics.renderItem(icon, x + 2, y + 3);
            graphics.renderItemDecorations(font, icon, x + 2, y + 3);
            var piece = slot == null ? Armour.piece(icon) : Armour.piece(icon, slot);
            int sockets = piece == null ? 0 : piece.sockets().size(), right = x + width - PanelLine.MARGIN;
            var jewels = Armour.jewels(icon);
            for (int i = 0; i < sockets; i++) {
                int down = y + 2 + i * (SOCKET + 2);
                graphics.renderOutline(right - SOCKET, down, SOCKET, SOCKET, COLOR);
                if (!jewels.get(i).isEmpty()) {
                    graphics.fill(right - SOCKET + 1, down + 1, right - 1, down + SOCKET - 1, COLOR);
                }
            }
            var name = font.split(icon.getHoverName(), right - (sockets > 0 ? SOCKET + 2 : 0) - x - INDENT);
            for (int i = 0; i < Math.min(2, name.size()); i++) {
                graphics.drawString(font, name.get(i), x + INDENT, name.size() == 1 ? y + 7 : y + 2 + 10 * i, Panel.TEXT);
            }
        }
    }

    // Drawing

    /** Another size, or another screen: nothing of the one before stays. */
    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Pre event) {
        left = right = null;
    }

    @SubscribeEvent
    static void onBackground(ContainerScreenEvent.Render.Background event) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            place(event.getContainerScreen(), player);
            for (View view : shown()) {
                draw(event.getGuiGraphics(), view, event.getMouseX(), event.getMouseY());
            }
        }
    }

    private static List<View> shown() {
        return Arrays.asList(left, right).stream().filter(view -> view != null).toList();
    }

    private static void draw(GuiGraphics graphics, View view, int mouseX, int mouseY) {
        var font = Minecraft.getInstance().font;
        Panel.frame(graphics, view.x, view.y, view.width, view.height);
        int x = view.x + BORDER, right = view.x + view.width - BORDER, top = view.top(), bottom = view.bottom();
        if (view.pages.size() == 1) {
            graphics.drawString(font, view.shown.title, x + 2, view.y + BORDER + 3, Panel.HEADING);
        } else {
            for (Page one : view.pages) {
                int from = view.tab(one), to = from + view.tabWidth(one), y = view.y + BORDER;
                boolean open = one == view.shown;
                graphics.fill(from, y, to, y + TITLE - 2, open ? CHOSEN : one == view.pageAt(mouseX, mouseY) ? HOVERED : Panel.WELL);
                if (open) {
                    graphics.fill(from, y + TITLE - 3, to, y + TITLE - 2, PICKED);
                }
                graphics.drawString(font, one.title, from + (to - from - font.width(one.title) + 1) / 2, y + 3, open ? Panel.TEXT : Panel.FAINT);
            }
        }
        graphics.fill(x, top, right, bottom, Panel.WELL);
        graphics.enableScissor(x, top, right, bottom);
        int y = top - view.scroll();
        for (PanelLine line : view.lines) {
            if (y + line.height() > top && y < bottom) {
                line.draw(graphics, font, x, y, right - x);
            }
            y += line.height();
        }
        graphics.disableScissor();
        Panel.bar(graphics, right, top, bottom, view.scroll(), length(view.lines));
    }

    /** Above everything else. */
    @SubscribeEvent
    static void onRendered(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !belongsTo(screen) || !screen.getMenu().getCarried().isEmpty()) {
            return;
        }
        var font = Minecraft.getInstance().font;
        for (View view : shown()) {
            PanelLine line = view.lineAt(event.getMouseX(), event.getMouseY());
            if (line != null && !line.icon().isEmpty()) {
                event.getGuiGraphics().renderTooltip(font, line.icon(), event.getMouseX(), event.getMouseY());
            } else if (line != null && !line.help().isEmpty()) {
                event.getGuiGraphics().renderTooltip(font, line.help().stream().flatMap(text -> font.split(text, PanelRoom.MOST).stream()).toList(),
                        DefaultTooltipPositioner.INSTANCE, event.getMouseX(), event.getMouseY());
            }
        }
    }

    /** The effects of the player go after the panel on the right, with their names if there is still room. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onEffects(ScreenEvent.RenderInventoryMobEffects event) {
        if (belongsTo(event.getScreen()) && right != null) {
            event.setHorizontalOffset(right.x + right.width + PanelRoom.GAP);
            if (event.getScreen().width - event.getHorizontalOffset() < EFFECT_NAMES) {
                event.setCompact(true);
            }
        }
    }

    // The mouse

    /** They belong to the inventory: a click on them must not throw what the cursor carries. */
    public static boolean isOn(Screen screen, double mouseX, double mouseY) {
        return belongsTo(screen) && shown().stream().anyMatch(view -> view.has(mouseX, mouseY));
    }

    @SubscribeEvent
    static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (belongsTo(event.getScreen())) {
            for (View view : shown()) {
                Page chosen = view.pageAt(event.getMouseX(), event.getMouseY());
                if (chosen != null) {
                    page = chosen;
                    scrolls[view.side] = 0;
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (belongsTo(event.getScreen())) {
            for (View view : shown()) {
                if (view.has(event.getMouseX(), event.getMouseY())) {
                    scrolls[view.side] = view.scroll() - (int) (event.getScrollDeltaY() * SCROLL_STEP);
                    event.setCanceled(true);
                }
            }
        }
    }
}
