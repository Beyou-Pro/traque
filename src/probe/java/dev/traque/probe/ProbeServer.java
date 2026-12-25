package dev.traque.probe;

import dev.traque.Traque;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Puts the hunter side-on, four blocks in front of the watcher. */
@EventBusSubscriber(modid = Traque.ID)
final class ProbeServer {
    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if ("server".equals(System.getProperty("traque.probe")) && event.getEntity() instanceof ServerPlayer player) {
            boolean hunter = player.getGameProfile().getName().equals("Hunter");
            player.teleportTo(player.serverLevel(), 0.5, -60, hunter ? 0.5 : 4.5, hunter ? 90 : 180, hunter ? 0 : 10);
        }
    }
}
