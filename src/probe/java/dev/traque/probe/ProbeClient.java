package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.client.PlayerAnimations;
import dev.traque.net.SwingRequest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.AbstractClientPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The hunter spams swings; the watcher checks that it sees them, and how often. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
final class ProbeClient {
    private static final String ROLE = System.getProperty("traque.probe", "");
    private static final int SWINGS_TO_SEE = 4;
    private static int together, seen, sinceStart;
    private static long lastStart;
    private static boolean wasActive;

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ROLE.isEmpty() || mc.level == null || mc.player == null) return;
        AbstractClientPlayer other = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
        if (other == null) {
            if (ROLE.equals("hunter") && together > 0) mc.stop();
            return;
        }
        together++;
        if (ROLE.equals("hunter")) {
            // One second on, two seconds off: the spam must not produce extra swings.
            if (together > 100 && together % 60 < 20) PacketDistributor.sendToServer(new SwingRequest());
            return;
        }
        if (together == 90) shot(mc, "idle");
        boolean active = PlayerAnimations.combatLayer(other).isActive();
        if (active && !wasActive) {
            seen++;
            sinceStart = 0;
            Traque.LOGGER.info("PROBE swing {} seen, {} ticks after the previous one", seen, mc.level.getGameTime() - lastStart);
            lastStart = mc.level.getGameTime();
        }
        wasActive = active;
        if (active && seen == 2 && (sinceStart == 5 || sinceStart == 11 || sinceStart == 16)) shot(mc, "swing-" + sinceStart);
        sinceStart++;
        if (seen >= SWINGS_TO_SEE && !active) {
            Traque.LOGGER.info("PROBE PASS");
            mc.stop();
        } else if (together > 900) {
            Traque.LOGGER.error("PROBE FAIL: only {} swings seen", seen);
            mc.stop();
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), text -> Traque.LOGGER.info("PROBE {}", text.getString()));
    }
}
