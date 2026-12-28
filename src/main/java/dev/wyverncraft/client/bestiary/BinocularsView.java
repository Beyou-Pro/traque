package dev.wyverncraft.client.bestiary;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Sight;
import dev.wyverncraft.bestiary.BinocularsItem;
import dev.wyverncraft.bestiary.rules.Observation;
import dev.wyverncraft.client.camera.HuntingCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;

/** What is seen through the binoculars: closer, between two lenses, with a ring that fills while a beast stays in view. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class BinocularsView {
    private static final ResourceLocation LENSES = Wyverncraft.id("textures/gui/binoculars.png");
    /** Less than the spyglass, whose view is ten times closer: a beast has to fit, and to be followed. */
    private static final float FIELD = 0.25f;
    private static final int DOTS = 40, RADIUS = 26, TEXT_BELOW = 36;
    private static final int LIT = 0xFFF2D682, DIM = 0x60FFFFFF, DONE = 0xFF7FC97A;

    /** The view to go back to, or null when the player already looked through their own eyes. */
    @Nullable
    private static CameraType before;

    private BinocularsView() {}

    /** They only work in the first person: it is shown meanwhile. */
    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        CameraType now = mc.options.getCameraType();
        if (mc.player == null) {
            return;
        }
        if (BinocularsItem.isLookingThrough(mc.player)) {
            if (!now.isFirstPerson()) {
                before = now;
                HuntingCamera.show(CameraType.FIRST_PERSON);
            }
        } else if (before != null) {
            HuntingCamera.show(before);
            before = null;
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (before != null) {
            Minecraft.getInstance().options.setCameraType(before);
            before = null;
        }
    }

    @SubscribeEvent
    static void onField(ComputeFovModifierEvent event) {
        if (BinocularsItem.isLookingThrough(event.getPlayer()) && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            event.setNewFovModifier(FIELD);
        }
    }

    /** Instead of the single round view of the spyglass. */
    @SubscribeEvent
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (event.getName().equals(VanillaGuiLayers.CAMERA_OVERLAYS) && mc.player != null && BinocularsItem.isLookingThrough(mc.player)
                && mc.options.getCameraType().isFirstPerson()) {
            event.setCanceled(true);
            lenses(event.getGuiGraphics());
            watched(event.getGuiGraphics(), mc, mc.player);
        }
    }

    /** As high as the window. A window that is wider than them is black on both sides. */
    private static void lenses(GuiGraphics graphics) {
        int height = graphics.guiHeight(), width = 2 * height, left = (graphics.guiWidth() - width) / 2;
        RenderSystem.enableBlend();
        graphics.blit(LENSES, left, 0, 0, 0, width, height, width, height);
        RenderSystem.disableBlend();
        if (left > 0) {
            graphics.fill(0, 0, left, height, 0xFF000000);
            graphics.fill(left + width, 0, graphics.guiWidth(), height, 0xFF000000);
        }
    }

    private static void watched(GuiGraphics graphics, Minecraft mc, LocalPlayer player) {
        Observation observation = BinocularsItem.observation(player);
        var beast = observation == null || mc.level == null ? null : Sight.living(mc.level.getEntity(observation.beast()));
        if (beast == null) {
            return;
        }
        boolean known = ClientBestiary.knows(beast.getType());
        int x = graphics.guiWidth() / 2, y = graphics.guiHeight() / 2;
        for (int i = 0; i < DOTS; i++) {
            float angle = Mth.TWO_PI * i / DOTS;
            int dotX = x + Math.round(Mth.sin(angle) * RADIUS), dotY = y - Math.round(Mth.cos(angle) * RADIUS);
            graphics.fill(dotX - 1, dotY - 1, dotX + 1, dotY + 1, known ? DONE : i < observation.progress() * DOTS ? LIT : DIM);
        }
        Component text = known ? beast.getType().getDescription() : Component.translatable("hud.wyverncraft.observing");
        graphics.drawCenteredString(mc.font, text, x, y + TEXT_BELOW, known ? DONE : LIT);
        if (known) {
            graphics.drawCenteredString(mc.font, Component.translatable("hud.wyverncraft.in_bestiary"), x, y + TEXT_BELOW + 11, 0xFFF0E6D8);
        }
    }
}
