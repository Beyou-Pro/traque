package dev.traque.client;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.Swings;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatRules;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import dev.traque.net.AttackAnswer;
import dev.traque.net.AttackRequest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The left mouse button while the weapon is out. Attacks start at once on this client, then follow the answer of the server. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
public final class ClientSwings {
    private ClientSwings() {}

    static boolean isWeaponOut(LocalPlayer player) {
        return player != null && !CombatRules.canUseItems(Combat.get(player));
    }

    /** Takes the clicks before the game turns them into its own attacks. */
    @SubscribeEvent
    static void onBeforeTick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (isWeaponOut(mc.player) && ClientCombat.consumeAll(mc.options.keyAttack)) {
            ClientActions.pressLeft();
        }
    }

    static boolean tryStart(LocalPlayer player, CombatAction action) {
        CombatState next = Swings.start(player, action);
        if (next == Combat.get(player)) {
            return false;
        }
        begin(player, next);
        ClientActions.sent();
        PacketDistributor.sendToServer(new AttackRequest(action, player.getYRot()));
        return true;
    }

    /** Also used when the rules end a charge that was held for too long. */
    static void begin(LocalPlayer player, CombatState state) {
        Swings.face(player, player.getYRot());
        Combat.store(player, state);
        PlayerAnimations.playFor(player, state.stance());
    }

    /** Ends the charge that nothing holds any more. */
    static void letGo(LocalPlayer player, boolean leftHeld) {
        if (Combat.get(player).stance() == Stance.CHARGING && !leftHeld) {
            tryStart(player, CombatAction.RELEASE);
        }
    }

    public static void onAnswer(AttackAnswer message) {
        var player = Minecraft.getInstance().player;
        if (!ClientActions.answered() || player == null) {
            return;
        }
        CombatState mine = Combat.get(player);
        CombatState real = message.state();
        if (!message.accepted()) {
            if (mine.stance() != real.stance()) {
                PlayerAnimations.stop(player);
            }
            ClientCombat.adopt(player, real);
        } else if (mine.stance() == real.stance()) {
            // Already swinging here: keep our own clock, take what the server decided.
            Combat.store(player, new CombatState(mine.stance(), mine.ticks(), real.stamina(), real.armed(), real.charge()));
        }
    }

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        if (CombatRules.isRooted(Combat.get(event.getEntity()))) {
            var input = event.getInput();
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
        }
    }
}
