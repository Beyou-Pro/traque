package dev.wyverncraft.client;

import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Top left corner. Hidden when the weapon is away and stamina is full. */
final class StaminaBar {
    static final int LEFT = 8, TOP = 8;
    private static final int WIDTH = 90, HEIGHT = 5;
    /** Half a boss bar and some air: at a big scale, the middle of the screen comes close to the corner. */
    private static final int KEPT_FOR_BOSSES = 95;
    private static final int FRAME = 0xC0101010, READY = 0xFFE0B040, TOO_LOW = 0xFFB04030;

    private StaminaBar() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        var state = Combat.get(mc.player);
        if (Combat.isResting(state)) {
            return;
        }
        int width = width(graphics);
        int filled = Mth.ceil(width * state.stamina() / CombatRules.MAX_STAMINA);
        graphics.fill(LEFT - 1, TOP - 1, LEFT + width + 1, TOP + HEIGHT + 1, FRAME);
        graphics.fill(LEFT, TOP, LEFT + filled, TOP + HEIGHT,
                state.stamina() >= CombatRules.ROLL_COST ? READY : TOO_LOW);
    }

    static int width(GuiGraphics graphics) {
        return Math.min(WIDTH, graphics.guiWidth() / 2 - KEPT_FOR_BOSSES - LEFT);
    }
}
