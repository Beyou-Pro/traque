package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.Panel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Where the hunter tries on what is chosen, or all of its set, and can be turned around. */
final class FittingRoom {
    private static final int BUTTON = 20;

    private final LocalPlayer hunter;
    private final ForgeCatalogue catalogue;
    final Mannequin mannequin;
    /** Whether the hunter tries on all the set of what is chosen. */
    private boolean wholeSet;
    private ItemStack made = ItemStack.EMPTY;
    private boolean open, turning;
    private ScreenRectangle area;
    private Button whole;

    FittingRoom(LocalPlayer hunter, ForgeCatalogue catalogue) {
        this.hunter = hunter;
        this.catalogue = catalogue;
        mannequin = new Mannequin(hunter);
    }

    /** @return the button that belongs to it, for the screen */
    Button place(ScreenRectangle area, Runnable onChange) {
        this.area = area;
        whole = Button.builder(Component.empty(), button -> {
            wholeSet = !wholeSet;
            onChange.run();
        }).bounds(area.left(), area.bottom() - BUTTON, area.width(), BUTTON).build();
        return whole;
    }

    /**
     * @param made what is chosen, as it leaves the forge
     * @param open whether the hunter is on the screen
     */
    void tryOn(ItemStack made, boolean open) {
        this.made = made;
        this.open = open;
        String set = wearableSet();
        List<ItemStack> tried = new ArrayList<>();
        if (set != null && wholeSet) {
            tried.addAll(catalogue.pieces(set));
        }
        // After the others: it may be better than a new one.
        tried.add(made);
        mannequin.dress(tried);
        whole.visible = set != null && open;
        whole.setMessage(Component.translatable(wholeSet ? "forge.wyverncraft.try_piece" : "forge.wyverncraft.try_set"));
    }

    /** The set that can be tried on as a whole, or null. */
    private String wearableSet() {
        String set = Mannequin.canWear(made, hunter) ? ForgeCatalogue.set(made) : null;
        return set != null && ForgeCatalogue.isSet(set) && catalogue.pieces(set).size() > 1 ? set : null;
    }

    /** Says what the hunter has on. */
    Component worn() {
        String set = wearableSet();
        return !Mannequin.canWear(made, hunter) ? Component.translatable("forge.wyverncraft.without")
                : Component.translatable("forge.wyverncraft.with", set != null && wholeSet ? ForgeCatalogue.setName(set) : made.getHoverName());
    }

    void draw(GuiGraphics graphics) {
        if (open) {
            graphics.fill(area.left(), area.top(), area.right(), area.bottom(), Panel.WELL);
            mannequin.draw(graphics, area.left(), area.top(), area.right(), area.bottom() - (whole.visible ? BUTTON : 0));
        }
    }

    /** The button of the mouse goes down there. */
    void press(double mouseX, double mouseY) {
        turning = open && area.containsPoint((int) mouseX, (int) mouseY) && !whole.isMouseOver(mouseX, mouseY);
    }

    void release() {
        turning = false;
    }

    /** @return whether it turned the hunter */
    boolean drag(double pixels) {
        if (turning) {
            mannequin.turn(pixels);
        }
        return turning;
    }
}
