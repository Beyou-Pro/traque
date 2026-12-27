package dev.wyverncraft.net;

import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.beast.carving.CarveRequest;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.CarvingChanged;
import dev.wyverncraft.client.CameraKick;
import dev.wyverncraft.client.ClientCarving;
import dev.wyverncraft.client.ClientCombat;
import dev.wyverncraft.client.ClientRolls;
import dev.wyverncraft.client.ClientSwings;
import dev.wyverncraft.client.ElementEffects;
import dev.wyverncraft.client.hunt.ClientHunts;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class WyverncraftNetwork {
    private static final String PROTOCOL = "15";

    private WyverncraftNetwork() {}

    /** The client lambda bodies only run on clients, so a dedicated server never loads the client classes. */
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);

        // Draw and sheathe
        registrar.playToServer(DrawRequest.TYPE, DrawRequest.CODEC, (message, context) ->
                Combat.tryStart((ServerPlayer) context.player(), message.draw() ? CombatAction.DRAW : CombatAction.SHEATHE));
        registrar.playToClient(StanceChanged.TYPE, StanceChanged.CODEC,
                (message, context) -> ClientCombat.onStanceChanged(message));

        // Health and stamina
        registrar.playToClient(StaminaChanged.TYPE, StaminaChanged.CODEC,
                (message, context) -> ClientCombat.onStaminaChanged(message));
        registrar.playToClient(VitalsChanged.TYPE, VitalsChanged.CODEC,
                (message, context) -> Recovery.follow(context.player(), message));

        // Equipment and skills
        registrar.playToClient(EquipmentChanged.TYPE, EquipmentChanged.CODEC,
                (message, context) -> ClientCombat.onEquipmentChanged(message));
        registrar.playToClient(SkillTimersChanged.TYPE, SkillTimersChanged.CODEC,
                (message, context) -> Skills.follow(context.player(), message));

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
        registrar.playToServer(AimRequest.TYPE, AimRequest.CODEC, (message, context) ->
                Aims.answer((ServerPlayer) context.player(), message));
        registrar.playToClient(AttackAnswer.TYPE, AttackAnswer.CODEC,
                (message, context) -> ClientSwings.onAnswer(message));
        registrar.playToClient(Impact.TYPE, Impact.CODEC,
                (message, context) -> CameraKick.onImpact(message));
        registrar.playToClient(ElementImpact.TYPE, ElementImpact.CODEC,
                (message, context) -> ElementEffects.play(message));

        // Guard
        registrar.playToClient(GuardHit.TYPE, GuardHit.CODEC,
                (message, context) -> ClientCombat.onGuardHit(message));

        // Carving
        registrar.playToServer(CarveRequest.TYPE, CarveRequest.CODEC, (message, context) ->
                Carving.answer((ServerPlayer) context.player(), message));
        registrar.playToClient(CarvingChanged.TYPE, CarvingChanged.CODEC,
                (message, context) -> ClientCarving.onChanged(message));

        // Hunts and parties. What a player asks for goes through the command /hunt.
        registrar.playToClient(HuntBookChanged.TYPE, HuntBookChanged.CODEC,
                (message, context) -> ClientHunts.onChanged(message));
    }
}
