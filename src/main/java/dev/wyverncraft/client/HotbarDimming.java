package dev.wyverncraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Darkens the hotbar while it is locked. It tints the drawing itself, so it fits any scale and resource pack, and nothing else. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class HotbarDimming {
    private static final float DARKEST = 0.4f, FADE_MILLIS = 250;

    /** From 0, as usual, to 1, locked. */
    private static float amount;
    private static long last;

    private HotbarDimming() {}

    /** Last, once no other mod can cancel the hotbar any more. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBefore(RenderGuiLayerEvent.Pre event) {
        var player = Minecraft.getInstance().player;
        if (player == null || !event.getName().equals(VanillaGuiLayers.HOTBAR)) {
            return;
        }
        long now = Util.getMillis();
        float step = (now - last) / FADE_MILLIS;
        last = now;
        amount = Mth.clamp(amount + (Equipment.isHotbarLocked(player) ? step : -step), 0, 1);
        if (amount > 0) {
            float light = Mth.lerp(amount * amount * (3 - 2 * amount), 1, DARKEST);
            event.getGuiGraphics().flush();
            RenderSystem.setShaderColor(light, light, light, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onAfter(RenderGuiLayerEvent.Post event) {
        if (amount > 0 && event.getName().equals(VanillaGuiLayers.HOTBAR)) {
            event.getGuiGraphics().flush();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
}
