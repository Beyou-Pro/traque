package dev.wyverncraft.client;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillTimers;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Under the bars of the hunter, the skills that waited for something and that count now. A line tells the time left. What depends on
 * the part that is struck is not there: nobody knows it before the blow.
 */
final class SkillMarks {
    private static final int SIZE = 13, STEP = SIZE + 1, IN_A_ROW = 4;
    private static final int FRAME = 0xD0101010, STRONG = 0xFFE0B040, TIME = 0xFFE8E0D0;

    private SkillMarks() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().options.hideGui || player.isSpectator()) {
            return;
        }
        var worn = Armour.worn(player);
        var now = Skills.now(player);
        now.removeIf(condition -> !worn.awaits(condition));
        if (now.isEmpty()) {
            return;
        }
        var known = Armour.catalogue(player.registryAccess());
        var timers = Skills.timers(player);
        int shown = 0, top = HuntingBars.marksTop(player);
        for (var skill : worn.skills().entrySet()) {
            for (var condition : known.skill(skill.getKey()).level(skill.getValue()).keySet()) {
                if (now.contains(condition)) {
                    int most = condition == Condition.RESTED ? SkillTimers.GRACE_TICKS : worn.ticks(condition);
                    draw(graphics, skill.getKey(), HuntingBars.LEFT - 1 + shown % IN_A_ROW * STEP, top + shown / IN_A_ROW * STEP,
                            most == 0 ? 1 : (float) timers.left(condition) / most, condition == Condition.LONG_CHAIN);
                    shown++;
                }
            }
        }
    }

    /** @param left part of the time, 1 for what does not end by itself */
    private static void draw(GuiGraphics graphics, String skill, int x, int y, float left, boolean strong) {
        graphics.fill(x, y, x + SIZE, y + SIZE, strong ? STRONG : FRAME);
        graphics.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, FRAME);
        SkillsScreen.icon(graphics, skill, x + 2, y + 1);
        if (left < 1) {
            graphics.fill(x + 1, y + SIZE - 2, x + 1 + Mth.ceil((SIZE - 2) * left), y + SIZE - 1, TIME);
        }
    }
}
