package dev.traque.net;

import dev.traque.client.ClientCombat;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatAction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class TraqueNetwork {
    private static final String PROTOCOL = "2";

    private TraqueNetwork() {}

    /** The client lambda bodies only run on clients, so a dedicated server never loads the client classes. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);

        // Draw and sheathe
        registrar.playToServer(DrawRequest.TYPE, DrawRequest.CODEC, (message, context) ->
                Combat.tryStart((ServerPlayer) context.player(), message.draw() ? CombatAction.DRAW : CombatAction.SHEATHE));
        registrar.playToClient(StanceChanged.TYPE, StanceChanged.CODEC,
                (message, context) -> ClientCombat.onStanceChanged(message));
    }
}
