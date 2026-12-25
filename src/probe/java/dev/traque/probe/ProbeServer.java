package dev.traque.probe;

import dev.traque.Traque;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Puts the armed hunter side-on, in front of the watcher. */
@EventBusSubscriber(modid = Traque.ID)
final class ProbeServer {
    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if ("server".equals(System.getProperty("traque.probe")) && event.getEntity() instanceof ServerPlayer player) {
            boolean hunter = player.getGameProfile().getName().equals("Hunter");
            player.teleportTo(player.serverLevel(), hunter ? 2 : 0.5, -60, hunter ? 0.5 : 5.5, hunter ? 90 : 180, hunter ? 0 : 10);
            if (hunter) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traque.HUNTERS_GREATSWORD.get()));
            }
        }
    }
}
