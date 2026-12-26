package dev.traque.client;

import dev.traque.damage.Weapons;
import dev.traque.damage.rules.Edge;
import dev.traque.damage.rules.Sharpness;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Under the stamina, while a greatsword is in the main hand: a small blade in the colour of the present level. As it wears
 * down from the tip, the next level shows through. The studs below are all the levels of the weapon, the present one is bigger.
 */
final class SharpnessBar {
    private static final int LEFT = StaminaBar.LEFT, TOP = StaminaBar.TOP + 11;
    /** Pommel, grip and guard; then the blade. */
    private static final int HILT = 11, BLADE_HEIGHT = 6;
    private static final int STUD_WIDTH = 7, STUD_GAP = 2, STUDS_TOP = BLADE_HEIGHT + 2;
    private static final int FRAME = 0xE0101010, GRIP = 0xFF7A5638, METAL = 0xFFB9BEC8, NOTHING_LEFT = 0xFF34343A;
    private static final int WHITE = 0xFFFFFF;
    private static final int LOSS_MILLIS = 600, SHARPENED_MILLIS = 700, GLINT = 10;

    private enum Signal { NONE, LOSS, SHARPENED }

    // What is shown. Worked out again only when the weapon or its wear changes.
    private static Item item;
    private static int slot = -1, lost;
    private static Edge edge;
    private static Sharpness level;
    private static float share;
    private static int behind;

    private static Signal signal = Signal.NONE;
    private static int fallen;
    private static long since;

    private SharpnessBar() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) {
            item = null;
            return;
        }
        ItemStack weapon = mc.player.getMainHandItem();
        if (mc.options.hideGui || mc.player.isSpectator() || !Weapons.isGreatsword(weapon)) {
            return;
        }
        follow(weapon, mc.player.getInventory().selected);
        draw(graphics, StaminaBar.width(graphics));
    }

    private static void follow(ItemStack weapon, int selected) {
        Edge newEdge = Weapons.edge(weapon);
        int newLost = Weapons.edgeLost(weapon);
        boolean same = weapon.is(item) && selected == slot && newEdge.equals(edge);
        if (same && newLost == lost) {
            return;
        }
        Sharpness before = level;
        boolean sharpened = same && newLost < lost;
        item = weapon.getItem();
        slot = selected;
        edge = newEdge;
        lost = newLost;
        level = edge.level(lost);
        share = (float) edge.leftInLevel(lost) / edge.points().get(level.ordinal());
        behind = NOTHING_LEFT;
        for (int i = level.ordinal() - 1; i >= 0; i--) {
            if (edge.points().get(i) > 0) {
                behind = 0xFF000000 | SharpnessColors.shade(SharpnessColors.of(Sharpness.values()[i]), 0.45f);
                break;
            }
        }
        if (!same) {
            signal = Signal.NONE;
        } else if (sharpened) {
            start(Signal.SHARPENED);
        } else if (level != before) {
            fallen = SharpnessColors.of(before);
            start(Signal.LOSS);
        }
    }

    private static void start(Signal started) {
        signal = started;
        since = Util.getMillis();
    }

    private static void draw(GuiGraphics graphics, int width) {
        float time = signal == Signal.NONE ? 1 : (Util.getMillis() - since) / (float) (signal == Signal.LOSS ? LOSS_MILLIS : SHARPENED_MILLIS);
        if (time >= 1) {
            signal = Signal.NONE;
        }
        int color = SharpnessColors.of(level), frame = FRAME, x = LEFT;
        if (signal == Signal.LOSS) {
            // The blade shakes, in the colour that was just lost.
            x += Math.round(3 * (1 - time) * Mth.sin(time * 28));
            color = FastColor.ARGB32.lerp(time * time, fallen, color);
        }
        if (signal != Signal.NONE) {
            frame = 0xFF000000 | FastColor.ARGB32.lerp(time, WHITE, 0x101010);
        }

        // Hilt, longer below than above.
        graphics.fill(x - 1, TOP + 1, x + HILT - 2, TOP + 5, frame);
        graphics.fill(x, TOP + 2, x + 2, TOP + 4, METAL);
        graphics.fill(x + 2, TOP + 2, x + HILT - 3, TOP + 4, GRIP);
        graphics.fill(x + HILT - 4, TOP - 2, x + HILT, TOP + BLADE_HEIGHT + 2, frame);
        graphics.fill(x + HILT - 3, TOP - 1, x + HILT - 1, TOP + BLADE_HEIGHT + 1, METAL);

        int blade = x + HILT, length = width - HILT;
        int filled = Math.max(1, Mth.ceil((length - 1) * share));
        int glint = 0;
        if (signal == Signal.SHARPENED) {
            // A glint runs from the guard to the tip and leaves the new edge behind it.
            glint = Math.round((length + GLINT) * time);
            filled = Mth.clamp(glint - GLINT, 1, filled);
        }
        for (int row = 0; row < BLADE_HEIGHT; row++) {
            graphics.fill(blade - 1, TOP + row - 1, blade + rowLength(length, row) + 1, TOP + row + 2, frame);
        }
        for (int row = 0; row < BLADE_HEIGHT; row++) {
            int y = TOP + row, end = rowLength(length, row), edgeOfColor = Math.min(end, filled);
            // Darker on the back of the blade, brighter on its edge.
            int shaded = row == 0 ? SharpnessColors.shade(color, 0.78f)
                    : row == BLADE_HEIGHT - 1 ? FastColor.ARGB32.lerp(0.45f, color, WHITE) : color;
            graphics.fill(blade, y, blade + edgeOfColor, y + 1, 0xFF000000 | shaded);
            if (end > filled) {
                graphics.fill(blade + filled, y, blade + end, y + 1, behind);
                graphics.fill(blade + filled, y, blade + filled + 1, y + 1, FRAME);
            }
            if (signal == Signal.SHARPENED) {
                graphics.fill(blade + Mth.clamp(glint - GLINT, 0, end), y, blade + Mth.clamp(glint, 0, end), y + 1, 0xFF000000 | WHITE);
            }
        }
        studs(graphics, blade + 1, Math.min(STUD_WIDTH, length / edge.points().size() - STUD_GAP));
    }

    /** The point is at the bottom, on the side of the edge. */
    private static int rowLength(int length, int row) {
        return length - 2 * (BLADE_HEIGHT - 1 - row);
    }

    private static void studs(GuiGraphics graphics, int x, int width) {
        int y = TOP + STUDS_TOP;
        for (int i = 0; i < edge.points().size(); i++) {
            if (edge.points().get(i) == 0) {
                continue;
            }
            int color = SharpnessColors.of(Sharpness.values()[i]);
            boolean present = i == level.ordinal();
            graphics.fill(x - 1, y - 1, x + width + 1, y + (present ? 4 : 3), FRAME);
            graphics.fill(x, y, x + width, y + (present ? 3 : 2),
                    0xFF000000 | (i <= level.ordinal() ? color : SharpnessColors.shade(color, 0.25f)));
            x += width + STUD_GAP;
        }
    }
}
