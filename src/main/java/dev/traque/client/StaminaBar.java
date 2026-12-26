package dev.traque.client;

import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatRules;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Top left corner. Hidden when the weapon is away and stamina is full. */
final class StaminaBar {
    private static final int LEFT = 8, TOP = 8, WIDTH = 90, HEIGHT = 5;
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
        int filled = Mth.ceil(WIDTH * state.stamina() / CombatRules.MAX_STAMINA);
        graphics.fill(LEFT - 1, TOP - 1, LEFT + WIDTH + 1, TOP + HEIGHT + 1, FRAME);
        graphics.fill(LEFT, TOP, LEFT + filled, TOP + HEIGHT,
                state.stamina() >= CombatRules.ROLL_COST ? READY : TOO_LOW);
    }
}
