package dev.wyverncraft.client.forge;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.forge.ForgeRecipe;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The wishes at the bottom of the forge, each one a way to its recipe. Dark when it cannot be made yet. */
final class WishBanner {
    private static final int WISH = 20;

    private final Font font;
    private final ScreenRectangle area;
    private List<RecipeHolder<ForgeRecipe>> wishes = List.of();
    private Set<ResourceLocation> ready = Set.of();

    WishBanner(Font font, ScreenRectangle area) {
        this.font = font;
        this.area = area;
    }

    /** @param changed whether what can be made may have changed */
    void refresh(ForgeCatalogue catalogue, boolean changed) {
        var now = ClientWishes.recipes();
        if (changed || !now.equals(wishes)) {
            wishes = now;
            ready = wishes.stream().filter(catalogue::isReady).map(RecipeHolder::id).collect(Collectors.toSet());
        }
    }

    private int firstX() {
        return area.left() + 10 + font.width(Component.translatable("forge.wyverncraft.wishes"));
    }

    /** How many there is room for, with the number of the others. */
    private int shown() {
        return (area.right() - 20 - firstX()) / WISH;
    }

    /** Null when the pointer is elsewhere. */
    RecipeHolder<ForgeRecipe> at(double mouseX, double mouseY) {
        int x = (int) mouseX - firstX() + 1;
        return area.containsPoint((int) mouseX, (int) mouseY) && x >= 0 && x / WISH < Math.min(wishes.size(), shown()) ? wishes.get(x / WISH) : null;
    }

    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = area.left(), y = area.top();
        graphics.fill(x, y, area.right(), area.bottom(), Panel.WELL);
        Component title = Component.translatable(wishes.isEmpty() ? "forge.wyverncraft.no_wish" : "forge.wyverncraft.wishes");
        ForgeMarks.line(graphics, font, title, x + 4, y + 5, area.width() - 8, wishes.isEmpty() ? Panel.FAINT : Panel.HEADING);
        var under = at(mouseX, mouseY);
        for (int i = 0; i < Math.min(wishes.size(), shown()); i++) {
            ItemStack icon = wishes.get(i).value().icon();
            int at = firstX() + i * WISH;
            graphics.renderItem(icon, at, y + 1);
            graphics.renderItemDecorations(font, icon, at, y + 1);
            if (!ready.contains(wishes.get(i).id())) {
                ForgeMarks.outOfReach(graphics, at, y + 1);
            }
            if (wishes.get(i) == under) {
                ForgeMarks.outline(graphics, at - 1, y, 18, ForgeMarks.LIT);
            }
        }
        if (wishes.size() > shown()) {
            graphics.drawString(font, "+" + (wishes.size() - shown()), firstX() + shown() * WISH, y + 5, Panel.FAINT);
        }
    }
}
