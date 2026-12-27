package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/** The keys and the wheel do nothing to the hotbar while the weapon is out. The server refuses the same things. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class HotbarLock {
    private HotbarLock() {}

    private static boolean isLocked() {
        var player = Minecraft.getInstance().player;
        return player != null && Equipment.isHotbarLocked(player);
    }

    @SubscribeEvent
    static void onBeforeTick(ClientTickEvent.Pre event) {
        if (isLocked()) {
            var options = Minecraft.getInstance().options;
            for (var key : options.keyHotbarSlots) {
                ClientCombat.consumeAll(key);
            }
            ClientCombat.consumeAll(options.keySwapOffhand);
            ClientCombat.consumeAll(options.keyDrop);
        }
    }

    @SubscribeEvent
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (isLocked()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isPickBlock() && isLocked()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }
}
