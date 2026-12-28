package dev.wyverncraft.client.hub.social;

import dev.wyverncraft.client.Panel;
import dev.wyverncraft.hub.rules.Bout;
import dev.wyverncraft.hub.social.BoutShown;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** For the two who wrestle: the countdown, who is ahead, the keys and the time left. Our own side is on the left. */
final class BalanceBar {
    private static final int WIDTH = 200, HEIGHT = 8, TOP = 34, MARGIN = 8, LINE = 12;
    private static final int OURS = 0xFF7FC97A, THEIRS = 0xFFE07A6A, MARK = 0xFFF0E6D8;
    private static final float COUNT_SCALE = 4;

    /** Follows the balance smoothly. */
    private static float shown;

    private BalanceBar() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        BoutShown bout = mc.player == null ? null : ClientWrestling.boutOf(mc.player);
        if (bout == null || mc.options.hideGui) {
            shown = 0;
            return;
        }
        shown = Mth.lerp(Math.min(1, delta.getGameTimeDeltaTicks() * 0.3f), shown, ClientWrestling.lead(bout, mc.player));
        int middle = graphics.guiWidth() / 2, left = middle - WIDTH / 2, bar = TOP + LINE + 2;
        var options = mc.options;
        Component keys = Component.translatable(bout.phase() == Bout.Phase.PULLING ? "hud.wyverncraft.wrestling_pull" : "hud.wyverncraft.wrestling_ready",
                options.keyAttack.getTranslatedKeyMessage(), options.keyJump.getTranslatedKeyMessage());
        Component leave = Component.translatable("hud.wyverncraft.wrestling_leave", options.keyShift.getTranslatedKeyMessage());
        // Some languages and keys have long names.
        int half = Math.max(WIDTH, mc.font.width(keys)) / 2 + MARGIN;
        Panel.light(graphics, middle - half, TOP - 6, 2 * half, 3 * LINE + HEIGHT + 12);

        String time = bout.phase() == Bout.Phase.PULLING ? String.valueOf(seconds(bout)) : "";
        Component their = name(bout.firstId() == mc.player.getId() ? bout.secondId() : bout.firstId());
        int room = WIDTH / 2 - 12;
        String us = mc.font.plainSubstrByWidth(mc.player.getDisplayName().getString(), room), them = mc.font.plainSubstrByWidth(their.getString(), room);
        graphics.drawString(mc.font, us, left, TOP, OURS);
        graphics.drawString(mc.font, them, left + WIDTH - mc.font.width(them), TOP, THEIRS);
        graphics.drawCenteredString(mc.font, time, middle, TOP, Panel.HEADING);

        // Whoever is ahead pushes the mark to the other end.
        int mark = middle + Math.round(shown * WIDTH / 2);
        graphics.fill(left - 1, bar - 1, left + WIDTH + 1, bar + HEIGHT + 1, Panel.EDGE);
        graphics.fill(left, bar, mark, bar + HEIGHT, OURS);
        graphics.fill(mark, bar, left + WIDTH, bar + HEIGHT, THEIRS);
        graphics.fill(middle, bar, middle + 1, bar + HEIGHT, Panel.WELL);
        graphics.fill(mark - 1, bar - 3, mark + 2, bar + HEIGHT + 3, MARK);

        if (bout.phase() != Bout.Phase.OVER) {
            graphics.drawCenteredString(mc.font, keys, middle, bar + HEIGHT + 5, Panel.TEXT);
            graphics.drawCenteredString(mc.font, leave, middle, bar + HEIGHT + 5 + LINE, Panel.FAINT);
        }
        if (bout.phase() == Bout.Phase.COUNTDOWN) {
            graphics.pose().pushPose();
            graphics.pose().translate(middle, graphics.guiHeight() / 2f - 60, 0);
            graphics.pose().scale(COUNT_SCALE, COUNT_SCALE, 1);
            graphics.drawCenteredString(mc.font, String.valueOf(seconds(bout)), 0, 0, Panel.HEADING);
            graphics.pose().popPose();
        }
    }

    private static int seconds(BoutShown bout) {
        return Mth.positiveCeilDiv(bout.left(), 20);
    }

    private static Component name(int id) {
        Entity entity = Minecraft.getInstance().level.getEntity(id);
        return entity == null ? Component.empty() : entity.getDisplayName();
    }
}
