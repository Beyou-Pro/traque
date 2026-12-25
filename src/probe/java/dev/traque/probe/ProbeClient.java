package dev.traque.probe;

import com.mojang.blaze3d.platform.InputConstants;
import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.Stance;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The hunter presses the real keys: draw, roll, sheathe. The watcher checks that it sees all of it. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
final class ProbeClient {
    private static final String ROLE = System.getProperty("traque.probe", "");
    private static final List<Stance> EXPECTED = List.of(Stance.SHEATHED, Stance.DRAWING, Stance.DRAWN,
            Stance.ROLLING, Stance.DRAWN, Stance.ROLLING, Stance.DRAWN, Stance.SHEATHING, Stance.SHEATHED);
    private static final List<Stance> SEEN = new ArrayList<>();
    private static int together, sinceChange;
    private static Vec3 rollFrom;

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
        AbstractClientPlayer hunter = ROLE.equals("hunter") ? mc.player : other;
        if (ROLE.equals("hunter")) pressKeys();
        follow(mc, hunter);
        if (!ROLE.equals("watcher")) return;
        if (SEEN.equals(EXPECTED) && sinceChange > 20) {
            Traque.LOGGER.info("PROBE PASS");
            mc.stop();
        } else if (together > 900 || SEEN.size() > EXPECTED.size()) {
            Traque.LOGGER.error("PROBE FAIL: saw {}", SEEN);
            mc.stop();
        }
    }

    private static void pressKeys() {
        if (together == 120) press(GLFW.GLFW_KEY_R);
        if (together == 160) press(GLFW.GLFW_KEY_LEFT_ALT);
        // Walk while asking for a sprint, then roll to the right.
        var options = Minecraft.getInstance().options;
        options.keyUp.setDown(together >= 135 && together < 152);
        options.keySprint.setDown(together >= 135 && together < 152);
        if (together == 148) {
            boolean sprinting = Minecraft.getInstance().player.isSprinting();
            Traque.LOGGER.info("PROBE hunter {}: no sprint with the weapon out", sprinting ? "FAIL" : "ok");
        }
        options.keyRight.setDown(together >= 198 && together < 204);
        if (together == 200) press(GLFW.GLFW_KEY_LEFT_ALT);
        if (together == 240) press(GLFW.GLFW_KEY_R);
    }

    private static void press(int key) {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    private static void follow(Minecraft mc, AbstractClientPlayer hunter) {
        Stance stance = Combat.get(hunter).stance();
        if (SEEN.isEmpty() || SEEN.getLast() != stance) {
            SEEN.add(stance);
            sinceChange = 0;
            Traque.LOGGER.info("PROBE {} sees {} at x={}, stamina {}", ROLE, stance, hunter.getX(), Combat.get(hunter).stamina());
            if (rollFrom != null && (stance == Stance.SHEATHING || stance == Stance.ROLLING)) {
                double rolled = rollFrom.distanceTo(hunter.position());
                boolean right = Math.abs(rolled - 3) < 0.5;
                Traque.LOGGER.info("PROBE {} {}: rolled {} blocks", ROLE, right ? "ok" : "FAIL", rolled);
            }
        }
        if (stance == Stance.ROLLING && sinceChange == 0) rollFrom = hunter.position();
        if (sinceChange == 5 || sinceChange == 16) Screenshot.grab(mc.gameDirectory, ROLE + "-" + SEEN.size() + "-" + stance + "-" + sinceChange + ".png",
                mc.getMainRenderTarget(), text -> {});
        sinceChange++;
    }
}
