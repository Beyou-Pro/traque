package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** What the player pressed: remembered for a moment, started here at once, then answered by the server. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class ClientActions {
    private static final int REMEMBERED_TICKS = 8;
    /** Long enough for the answer of a slow server and the whole draw. */
    private static final int REMEMBERED_WHILE_DRAWING = 40;
    /** Both clocks drift by a tick or two, so a chained action waits a little to not reach the server too early. */
    static final int REST_TICKS = 2;
    /** For the same reason, narrower than what the server accepts. */
    private static final int BOTH_TICKS = CombatRules.BOTH_TICKS - 1;

    private static CombatAction wanted;
    private static int remembered;
    private static boolean askedToDraw;
    private static int rest;

    private static int unanswered;
    private static Stance predicted;

    private static int leftPressedAt = -100, rightPressedAt = -100;
    /** The left button is down and still has a charge to give. */
    private static boolean leftUnused;
    /** The guard key is down, and the guard was not broken since. */
    private static boolean guardWanted;

    private ClientActions() {}

    /** Starts this action now, or as soon as the current one allows it. */
    static void want(CombatAction action) {
        wanted = action;
        remembered = REMEMBERED_TICKS;
        askedToDraw = false;
    }

    /** Whether the server was asked to draw for something that is still wanted. */
    static boolean isDrawing() {
        return wanted != null && askedToDraw;
    }

    static void pressLeft(LocalPlayer player) {
        leftPressedAt = player.tickCount;
        leftUnused = true;
        want(isBoth(player, rightPressedAt) ? CombatAction.BOTH : CombatAction.PRIMARY);
    }

    static void pressRight(LocalPlayer player) {
        rightPressedAt = player.tickCount;
        want(isBoth(player, leftPressedAt) ? CombatAction.BOTH : CombatAction.SECONDARY);
    }

    /** Compares the two presses: a button that is only still down does not count. */
    private static boolean isBoth(LocalPlayer player, int otherPressedAt) {
        int since = player.tickCount - otherPressedAt;
        return since >= 0 && since <= BOTH_TICKS && !guardWanted && WeaponFamilies.moves(Equipment.weapon(player)).usesBoth();
    }

    static void pressGuard() {
        guardWanted = true;
        want(CombatAction.GUARD);
    }

    /** A guard that fell is not raised again by a key that simply stayed down. */
    static void guardBroken() {
        guardWanted = false;
    }

    /** An open screen or a lost window counts as letting go. */
    private static boolean isHeld(KeyMapping key) {
        var mc = Minecraft.getInstance();
        return key.isDown() && mc.screen == null && mc.isWindowActive();
    }

    // Answers of the server

    static void sent(CombatState expected) {
        unanswered++;
        predicted = expected.stance();
    }

    static boolean isAwaitingAnswer() {
        return unanswered > 0;
    }

    /** Counts one answer, and tells whether the server has now answered everything. */
    static boolean answered() {
        unanswered = Math.max(0, unanswered - 1);
        return unanswered == 0;
    }

    /**
     * Whether the last action became, on the server, the kind of move that was started here. Another attack than the one expected still began at
     * the same moment, and the same goes for a charge.
     */
    static boolean wasPredicted(CombatState real) {
        return real.stance() == predicted;
    }

    // Every tick

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (ClientCombat.consumeAll(ClientRolls.ROLL_KEY)) {
            want(CombatAction.ROLL);
        }
        var player = Minecraft.getInstance().player;
        if (player == null) {
            wanted = null;
            return;
        }
        boolean leftHeld = isHeld(Minecraft.getInstance().options.keyAttack);
        boolean rightHeld = isHeld(Minecraft.getInstance().options.keyUse);
        leftUnused &= leftHeld;
        guardWanted &= isHeld(ClientCombat.GUARD_KEY);

        CombatState state = Combat.get(player);
        if (state.stance() == Stance.DOWNED) {
            // Nothing pressed before or during the fall starts at its end. Only a guard key still down counts again.
            wanted = null;
            leftUnused = false;
        }
        boolean locked = isLocked(state);
        // What both buttons do is the one move that cuts another one at its very beginning, so it cannot wait.
        boolean resting = !locked && rest > 0 && !(wanted == CombatAction.BOTH && state.ticks() <= CombatRules.BOTH_TICKS);
        rest = locked ? REST_TICKS : Math.max(0, rest - 1);
        if (wanted == CombatAction.BOTH && leftHeld && rightHeld) {
            remembered = Math.max(remembered, REMEMBERED_TICKS);
        }
        if (wanted != null) {
            if (!resting && (!locked && start(player, wanted) || --remembered <= 0)) {
                wanted = null;
            }
        } else if (!locked && !resting && ClientSwings.isWeaponOut(player)) {
            startHeld(player, state.stance());
        }
        ClientSwings.letGo(player, leftHeld, rightHeld, guardWanted);
    }

    private static void startHeld(LocalPlayer player, Stance stance) {
        if (leftUnused) {
            start(player, CombatAction.PRIMARY);
        } else if (guardWanted && stance != Stance.GUARDING) {
            start(player, CombatAction.GUARD);
        }
    }

    /** Whether there is nothing left to wait for. */
    private static boolean start(LocalPlayer player, CombatAction action) {
        if (action == CombatAction.ROLL) {
            return ClientRolls.tryRoll(player);
        }
        if (action == CombatAction.SHEATHE) {
            return ClientCombat.trySheathe(player);
        }
        // A short press on the guard key only draws.
        if (action == CombatAction.GUARD && askedToDraw && !guardWanted) {
            return true;
        }
        CombatState state = Combat.get(player);
        if (state.stance() == Stance.SHEATHED) {
            if (action != CombatAction.SECONDARY && !askedToDraw && ClientCombat.tryDraw(player)) {
                askedToDraw = true;
                remembered = REMEMBERED_WHILE_DRAWING;
            }
            return false;
        }
        // The guard comes first when its key is held, so that the click is a kick and not a charge.
        if (action == CombatAction.PRIMARY && guardWanted && state.stance() != Stance.GUARDING && state.opening() == 0) {
            ClientSwings.tryStart(player, CombatAction.GUARD);
            return false;
        }
        if (!ClientSwings.tryStart(player, action)) {
            return false;
        }
        if (action == CombatAction.PRIMARY || action == CombatAction.BOTH) {
            leftUnused = false;
        } else if (action == CombatAction.SECONDARY && ClientSwings.holdsLeft(state)) {
            // The button that held this charge starts the next one after the tackle.
            leftUnused = isHeld(Minecraft.getInstance().options.keyAttack);
        }
        return true;
    }

    /** Whether the current move cannot be followed yet by what is wanted. Drawing counts: a blow asked one tick early is refused. */
    private static boolean isLocked(CombatState state) {
        return switch (state.stance()) {
            case DRAWING, ROLLING, DOWNED -> true;
            case ATTACKING -> !CombatRules.canFollow(state)
                    && (wanted != CombatAction.BOTH || CombatRules.tryStart(state, CombatAction.BOTH) == state);
            default -> false;
        };
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        wanted = null;
        unanswered = 0;
        rest = 0;
        leftUnused = false;
        guardWanted = false;
    }
}
