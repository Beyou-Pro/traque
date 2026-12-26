package dev.traque.net;

import dev.traque.client.CameraKick;
import dev.traque.client.ClientCombat;
import dev.traque.client.ClientRolls;
import dev.traque.client.ClientSwings;
import dev.traque.client.ElementEffects;
import dev.traque.combat.Combat;
import dev.traque.combat.Rolls;
import dev.traque.combat.Swings;
import dev.traque.combat.rules.CombatAction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class TraqueNetwork {
    private static final String PROTOCOL = "7";

    private TraqueNetwork() {}

    /** The client lambda bodies only run on clients, so a dedicated server never loads the client classes. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);

        // Draw and sheathe
        registrar.playToServer(DrawRequest.TYPE, DrawRequest.CODEC, (message, context) ->
                Combat.tryStart((ServerPlayer) context.player(), message.draw() ? CombatAction.DRAW : CombatAction.SHEATHE));
        registrar.playToClient(StanceChanged.TYPE, StanceChanged.CODEC,
                (message, context) -> ClientCombat.onStanceChanged(message));

        // Equipment
        registrar.playToClient(WeaponChanged.TYPE, WeaponChanged.CODEC,
                (message, context) -> ClientCombat.onWeaponChanged(message));

        // Roll
        registrar.playToServer(RollRequest.TYPE, RollRequest.CODEC, (message, context) ->
                Rolls.answer((ServerPlayer) context.player(), message));
        registrar.playToClient(RollStarted.TYPE, RollStarted.CODEC,
                (message, context) -> ClientRolls.onStarted(message));
        registrar.playToClient(RollRefused.TYPE, RollRefused.CODEC,
                (message, context) -> ClientRolls.onRefused(message));

        // Attacks
        registrar.playToServer(AttackRequest.TYPE, AttackRequest.CODEC, (message, context) ->
                Swings.answer((ServerPlayer) context.player(), message));
        registrar.playToClient(AttackAnswer.TYPE, AttackAnswer.CODEC,
                (message, context) -> ClientSwings.onAnswer(message));
        registrar.playToClient(Impact.TYPE, Impact.CODEC,
                (message, context) -> CameraKick.onImpact(message));
        registrar.playToClient(ElementImpact.TYPE, ElementImpact.CODEC,
                (message, context) -> ElementEffects.play(message));

        // Guard
        registrar.playToClient(GuardHit.TYPE, GuardHit.CODEC,
                (message, context) -> ClientCombat.onGuardHit(message));
    }
}
