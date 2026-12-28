package dev.wyverncraft.client;

import dev.wyverncraft.damage.SharpnessColors;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.Rarity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/** The frame and the "R3" around the icon of equipment, wherever the game draws an item in a slot. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class RarityFrame implements IItemDecorator {
    private static final int ICON = 16;
    /** Behind the icon, which the game draws around 150, and in front of the count, at 200. */
    private static final int BEHIND = 50, BEFORE = 210;
    /** Three pixels by five, a bit for each, for the font of the game would hide the icon. */
    private static final int R = 0b110_101_110_101_101;
    private static final int[] DIGITS = {0b111_101_101_101_111, 0b010_110_010_010_111, 0b110_001_010_100_111, 0b110_001_010_001_110, 0b101_101_111_001_001,
            0b111_100_110_001_110, 0b011_100_111_101_111, 0b111_001_010_010_010, 0b111_101_111_101_111, 0b111_101_111_001_110};

    /** On every item, for commands and data packs can give a rarity to any of them. */
    @SubscribeEvent
    static void onRegister(RegisterItemDecorationsEvent event) {
        var frame = new RarityFrame();
        BuiltInRegistries.ITEM.forEach(item -> event.register(item, frame));
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        draw(graphics, stack, x, y);
        return false;
    }

    /** For an icon that is drawn without its decorations. */
    public static void draw(GuiGraphics graphics, ItemStack stack, int x, int y) {
        int rarity = Rarity.of(stack);
        if (rarity == 0) {
            return;
        }
        int color = 0xFF000000 | Rarity.color(rarity), dark = 0xFF000000 | SharpnessColors.shade(color, 0.3f);
        graphics.fill(x, y, x + ICON, y + ICON, BEHIND, dark);
        graphics.fill(x - 1, y - 1, x + ICON + 1, y, BEFORE, color);
        graphics.fill(x - 1, y + ICON, x + ICON + 1, y + ICON + 1, BEFORE, color);
        graphics.fill(x - 1, y, x, y + ICON, BEFORE, color);
        graphics.fill(x + ICON, y, x + ICON + 1, y + ICON, BEFORE, color);

        String number = String.valueOf(rarity);
        // A pixel away from the frame, or the letters would melt into it.
        graphics.fill(x, y, x + 5 + 4 * number.length(), y + 7, BEFORE, dark);
        glyph(graphics, R, x + 1, y + 1, color);
        for (int i = 0; i < number.length(); i++) {
            glyph(graphics, DIGITS[number.charAt(i) - '0'], x + 5 + 4 * i, y + 1, color);
        }
    }

    private static void glyph(GuiGraphics graphics, int bits, int x, int y, int color) {
        for (int i = 0; i < 15; i++) {
            if ((bits >> 14 - i & 1) != 0) {
                graphics.fill(x + i % 3, y + i / 3, x + i % 3 + 1, y + i / 3 + 1, BEFORE, color);
            }
        }
    }
}
