package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.carving.CarveRequest;
import dev.wyverncraft.beast.carving.Carcass;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.CarvingChanged;
import dev.wyverncraft.client.camera.HuntingCamera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The use key on a carcass, and what the screen says about it. With the weapon out the same button strikes: the text says to sheathe first. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientCarving {
    private static final int WIDTH = 92, HEIGHT = 5, UNDER_CENTRE = 28;
    /** In third person the hunter stands in the middle: from the bottom, over the messages of the game. */
    private static final int OVER_MESSAGES = 100;
    private static final int FRAME = 0xD0101010, EMPTY = 0xB02A2A2E, FILLED = 0xFFB07AE0, FILLED_LIGHT = 0xFFD9B8F6, TEXT = 0xFFF0E8DC, QUIET = 0xFFA8A098;

    /** What the player looks at, or null. */
    private static Carcass aimed;
    /** The key went down on this carcass and is still down, -1 otherwise. */
    private static int heldOn = -1;
    /** The server is counting, since this many ticks. */
    private static boolean running;
    private static int ticks;

    private ClientCarving() {}

    private static int left(LocalPlayer player, Carcass carcass) {
        return carcass.carvings().left(player.getUUID());
    }

    /** In third person the carcass in front is enough, unless the use key opens what the player looks at. */
    @Nullable
    private static Carcass aimedAt(Minecraft mc, LocalPlayer player) {
        Carcass looked = Carving.aimedAt(player);
        return looked != null || !HuntingCamera.isBehind() || ClientSwings.isAimingAtUsableBlock(mc) ? looked
                : Carving.inFrontOf(player, heldOn < 0 ? null : aimed);
    }

    /** Whether the use key means carving now, and nothing else. */
    private static boolean takesKey(LocalPlayer player) {
        return player != null && aimed != null && Carving.canCarve(player) && !player.isUsingItem() && left(player, aimed) > 0;
    }

    /** Takes the clicks before the game gives them to the item in the hand. */
    @SubscribeEvent
    static void onBeforeTick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        aimed = player == null || mc.level == null ? null : aimedAt(mc, player);
        KeyMapping key = mc.options.keyUse;
        boolean ready = takesKey(player) && mc.screen == null, pressed = ready && ClientCombat.consumeAll(key);
        if (heldOn >= 0 && (!ready || !key.isDown() || ((Entity) aimed).getId() != heldOn)) {
            release();
        }
        if (pressed && heldOn < 0) {
            heldOn = ((Entity) aimed).getId();
            running = false;
            PacketDistributor.sendToServer(new CarveRequest(heldOn, true));
        }
        ticks = running ? ticks + 1 : 0;
    }

    private static void release() {
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new CarveRequest(heldOn, false));
        }
        heldOn = -1;
        running = false;
    }

    /** The game repeats a held click by itself. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && takesKey(Minecraft.getInstance().player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    public static void onChanged(CarvingChanged message) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.level.getEntity(message.targetId()) instanceof Carcass carcass)) {
            running = false;
            heldOn = -1;
            return;
        }
        int before = left(mc.player, carcass);
        carcass.carvings().setLeft(mc.player.getUUID(), message.left());
        if (message.targetId() != heldOn) {
            return;
        }
        running = message.running();
        ticks = 0;
        if (!running) {
            if (message.left() > 0 && message.left() < before) {
                // One is done and the key is still down: straight on with the next.
                PacketDistributor.sendToServer(new CarveRequest(heldOn, true));
            } else {
                // Interrupted: the key has to be pressed again.
                heldOn = -1;
            }
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        aimed = null;
        heldOn = -1;
        running = false;
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || aimed == null || mc.options.hideGui || mc.screen != null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        int left = left(player, aimed), middle = graphics.guiWidth() / 2, top = HuntingCamera.isBehind() ? graphics.guiHeight() - OVER_MESSAGES : graphics.guiHeight() / 2 + UNDER_CENTRE;
        Component text = left == 0 ? Component.translatable("hud.wyverncraft.carved")
                : ClientSwings.isWeaponOut(player) ? Component.translatable("hud.wyverncraft.sheathe_to_carve", ClientCombat.SHEATHE_KEY.getTranslatedKeyMessage())
                : Component.translatable("hud.wyverncraft.carve", mc.options.keyUse.getTranslatedKeyMessage(), left);
        int width = mc.font.width(text);
        graphics.fill(middle - width / 2 - 4, top - 3, middle + width / 2 + 4, top + 11, FRAME);
        graphics.drawString(mc.font, text, middle - width / 2, top, left == 0 ? QUIET : TEXT);
        if (running) {
            float part = Mth.clamp((ticks + delta.getGameTimeDeltaPartialTick(false)) / Carving.TICKS, 0, 1);
            int x = middle - WIDTH / 2, y = top + 14, end = x + Mth.ceil(WIDTH * part);
            graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, FRAME);
            graphics.fill(x, y, x + WIDTH, y + HEIGHT, EMPTY);
            graphics.fill(x, y, end, y + HEIGHT, FILLED);
            graphics.fill(x, y, end, y + 2, FILLED_LIGHT);
        }
    }
}
