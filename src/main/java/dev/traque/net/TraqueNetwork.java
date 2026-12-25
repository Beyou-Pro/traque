package dev.traque.net;

import dev.traque.combat.Swings;
import dev.traque.client.PlayerAnimations;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class TraqueNetwork {
    private static final String PROTOCOL = "1";

    private TraqueNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToServer(SwingRequest.TYPE, SwingRequest.CODEC, TraqueNetwork::onSwingRequest);
        // The lambda body only runs on clients, so the client class is never loaded by a dedicated server.
        registrar.playToClient(SwingStarted.TYPE, SwingStarted.CODEC,
                (message, context) -> PlayerAnimations.playSwing(message.playerId()));
    }

    private static void onSwingRequest(SwingRequest message, IPayloadContext context) {
        Player player = context.player();
        if (Swings.tryStart(player)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SwingStarted(player.getId()));
        }
    }
}
