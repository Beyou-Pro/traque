package dev.wyverncraft.client.hunt;

import com.mojang.math.Axis;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** What this client knows of its own rank, party and hunt, and the time left on the screen. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientHunts {
    private static final int MARGIN = 6, LINE = 11, UNDER_EFFECTS = 54, SEEN_FROM = 40;
    /** The time turns red below this. */
    private static final int LITTLE_TIME = 3 * 60 * 20;

    /** The room of the arrow. */
    private static final int ARROW = 18, ARROW_COLOR = 0xFF000000 | Panel.HEADING;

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

    public static HuntBookChanged book() {
        return book;
    }

    /** Minutes and seconds. */
    public static String timeLeft() {
        int seconds = (ticksLeft + 19) / 20;
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }

    private static boolean isHere(HuntBookChanged.Site site) {
        return Minecraft.getInstance().level.dimension().location().toString().equals(site.dimension());
    }

    private static double distance(HuntBookChanged.Site site) {
        var player = Minecraft.getInstance().player;
        return Math.sqrt(Mth.lengthSquared(site.x() - player.getX(), site.z() - player.getZ()));
    }

    /** How far the site of the contract is. */
    public static Component way(HuntBookChanged.Site site) {
        return isHere(site) ? Component.translatable("hud.wyverncraft.way", Math.round(distance(site))) : Component.translatable("hud.wyverncraft.other_world");
    }

    /** Points at the site as seen from the camera: up is straight ahead. */
    private static void arrow(GuiGraphics graphics, HuntBookChanged.Site site, float centerX, float centerY) {
        var mc = Minecraft.getInstance();
        double x = site.x() - mc.player.getX(), z = site.z() - mc.player.getZ();
        float turn = (float) Math.toDegrees(Math.atan2(-x, z)) - mc.gameRenderer.getMainCamera().getYRot();
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        for (int row = 0; row < 5; row++) {
            graphics.fill(-row, row - 5, row + 1, row - 4, ARROW_COLOR);
        }
        graphics.fill(-1, 0, 2, 5, ARROW_COLOR);
        graphics.pose().popPose();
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
        // Close enough, one looks for the beast itself.
        HuntBookChanged.Site site = hunt.site().filter(to -> !hunt.open() || !isHere(to) || distance(to) > SEEN_FROM).orElse(null);
        Component name = hunt.species().getDescription(), below = site != null ? way(site)
                : Component.translatable(hunt.hunters() == 1 ? "hud.wyverncraft.hunter" : "hud.wyverncraft.hunters", hunt.hunters());
        String time = hunt.open() ? timeLeft() : "";
        int left = site != null && isHere(site) ? ARROW : 0;
        int width = left + Math.max(mc.font.width(name) + 10 + mc.font.width(time), mc.font.width(below)) + 10;
        int x = graphics.guiWidth() - MARGIN - width, y = mc.player.getActiveEffects().isEmpty() ? MARGIN : UNDER_EFFECTS;
        Panel.light(graphics, x, y, width, 2 * LINE + 6);
        if (left > 0) {
            arrow(graphics, site, x + 11.5f, y + 3 + LINE);
        }
        graphics.drawString(mc.font, name, x + left + 5, y + 5, Panel.HEADING);
        graphics.drawString(mc.font, time, x + width - 5 - mc.font.width(time), y + 5, timeColor());
        graphics.drawString(mc.font, below, x + left + 5, y + 5 + LINE, site != null ? Panel.TEXT : Panel.FAINT);
    }
}
