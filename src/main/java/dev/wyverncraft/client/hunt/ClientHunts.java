package dev.wyverncraft.client.hunt;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** What this client knows of its own rank, party and hunt, and the time left on the screen. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientHunts {
    private static final int MARGIN = 6, LINE = 11, UNDER_EFFECTS = 54;
    /** The time turns red below this. */
    private static final int LITTLE_TIME = 3 * 60 * 20;

    private static HuntBookChanged book = HuntBookChanged.EMPTY;
    private static int ticksLeft;

    private ClientHunts() {}

    public static void onChanged(HuntBookChanged message) {
        book = message;
        ticksLeft = message.hunt().map(HuntBookChanged.Current::ticksLeft).orElse(0);
        if (Minecraft.getInstance().screen instanceof HuntScreen screen) {
            screen.refresh();
        }
    }

    static HuntBookChanged book() {
        return book;
    }

    /** Minutes and seconds. */
    static String timeLeft() {
        int seconds = (ticksLeft + 19) / 20;
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }

    static int timeColor() {
        return ticksLeft < LITTLE_TIME ? Panel.BAD : Panel.TEXT;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (ticksLeft > 0 && !Minecraft.getInstance().isPaused()) {
            ticksLeft--;
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        book = HuntBookChanged.EMPTY;
        ticksLeft = 0;
    }

    /** In the top right corner, under the effects of the game. */
    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || book.hunt().isEmpty()) {
            return;
        }
        HuntBookChanged.Current hunt = book.hunt().get();
        Component name = hunt.species().getDescription();
        String time = timeLeft();
        Component hunters = Component.translatable(hunt.hunters() == 1 ? "hud.wyverncraft.hunter" : "hud.wyverncraft.hunters", hunt.hunters());
        int width = Math.max(mc.font.width(name) + 10 + mc.font.width(time), mc.font.width(hunters)) + 10;
        int x = graphics.guiWidth() - MARGIN - width, y = mc.player.getActiveEffects().isEmpty() ? MARGIN : UNDER_EFFECTS;
        Panel.light(graphics, x, y, width, 2 * LINE + 6);
        graphics.drawString(mc.font, name, x + 5, y + 5, Panel.HEADING);
        graphics.drawString(mc.font, time, x + width - 5 - mc.font.width(time), y + 5, timeColor());
        graphics.drawString(mc.font, hunters, x + 5, y + 5 + LINE, Panel.FAINT);
    }
}
