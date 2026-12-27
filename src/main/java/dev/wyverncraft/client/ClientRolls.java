package dev.wyverncraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.net.RollRefused;
import dev.wyverncraft.net.RollRequest;
import dev.wyverncraft.net.RollStarted;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Rolls at once on this client, then follows the answer of the server. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientRolls {
    static final KeyMapping ROLL_KEY = new KeyMapping("key.wyverncraft.roll",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.wyverncraft");

    private ClientRolls() {}

    static boolean tryRoll(LocalPlayer player) {
        CombatState next = Rolls.start(player);
        if (next == Combat.get(player)) {
            return false;
        }
        Vec3 direction = wantedDirection(player);
        begin(player, direction, next);
        ClientActions.sent(next.stance());
        PacketDistributor.sendToServer(new RollRequest((float) direction.x, (float) direction.z));
        return true;
    }

    private static Vec3 wantedDirection(LocalPlayer player) {
        double left = player.input.leftImpulse;
        double forward = player.input.forwardImpulse;
        if (left == 0 && forward == 0) {
            forward = 1;
        }
        return new Vec3(left, 0, forward).normalize().yRot(-player.getYRot() * Mth.DEG_TO_RAD);
    }

    private static void begin(AbstractClientPlayer player, Vec3 direction, CombatState state) {
        player.setData(Wyverncraft.ROLL_DIRECTION, direction);
        Combat.store(player, state);
        PlayerAnimations.play(player, state.armed() ? PlayerAnimations.ROLL_ARMED : PlayerAnimations.ROLL);
    }

    public static void onStarted(RollStarted message) {
        var player = ClientCombat.findPlayer(message.playerId());
        if (player instanceof LocalPlayer) {
            // Already rolling here: keep our own clock, take what the server decided.
            if (ClientActions.answered()) {
                CombatState mine = Combat.get(player);
                Combat.store(player, new CombatState(
                        mine.stance(), mine.ticks(), message.state().stamina(), message.state().armed()));
            }
        } else if (player != null) {
            begin(player, new Vec3(message.x(), 0, message.z()), message.state());
        }
    }

    public static void onRefused(RollRefused message) {
        var player = Minecraft.getInstance().player;
        if (ClientActions.answered() && player != null) {
            if (Combat.get(player).stance() != message.state().stance()) {
                PlayerAnimations.stop(player);
            }
            ClientCombat.adopt(player, message.state());
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            Rolls.push(player);
        }
    }

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        if (Combat.get(event.getEntity()).stance() == Stance.ROLLING) {
            var input = event.getInput();
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
            input.shiftKeyDown = false;
        }
    }
}
