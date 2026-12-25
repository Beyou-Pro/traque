package dev.traque.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.traque.Traque;
import dev.traque.net.SwingRequest;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
final class TraqueClient {
    private static final KeyMapping TEST_SWING = new KeyMapping("key.traque.test_swing",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.traque");

    private TraqueClient() {}

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(PlayerAnimations::registerLayer);
    }

    @SubscribeEvent
    static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(TEST_SWING);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (TEST_SWING.consumeClick()) {
            pressed = true;
        }
        if (pressed && Minecraft.getInstance().player != null) {
            PacketDistributor.sendToServer(new SwingRequest());
        }
    }
}
