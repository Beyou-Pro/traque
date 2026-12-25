package dev.traque.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatRules;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import dev.traque.net.DrawRequest;
import dev.traque.net.StanceChanged;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Draw and sheathe on the client: the key, the local copy of the state, and what the stance forbids. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
public final class ClientCombat {
    static final KeyMapping DRAW_KEY = new KeyMapping("key.traque.draw",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.traque");

    private ClientCombat() {}

    static boolean consumeAll(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }

    /** Whether the weapon hangs on the back, including during a roll that started that way. */
    static boolean isOnBack(AbstractClientPlayer player) {
        CombatState state = Combat.get(player);
        return state.stance() == Stance.SHEATHED || state.stance() == Stance.ROLLING && !state.armed();
    }

    static AbstractClientPlayer findPlayer(int id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(id) instanceof AbstractClientPlayer player ? player : null;
    }

    public static void onStanceChanged(StanceChanged message) {
        var player = findPlayer(message.playerId());
        // Older than the roll being predicted: the answer to that roll will carry the right state.
        if (player == null || player instanceof LocalPlayer && ClientRolls.isAwaitingAnswer()) {
            return;
        }
        adopt(player, message.state());
    }

    static void adopt(AbstractClientPlayer player, CombatState state) {
        Stance before = Combat.get(player).stance();
        Combat.store(player, state);
        if (state.stance() == before) {
            return;
        }
        switch (state.stance()) {
            case DRAWING -> PlayerAnimations.play(player, PlayerAnimations.DRAW);
            case SHEATHING -> PlayerAnimations.play(player, PlayerAnimations.SHEATHE);
            case SHEATHED -> PlayerAnimations.stop(player);
            case DRAWN, ROLLING -> {}
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (!consumeAll(DRAW_KEY) || player == null || !Combat.canFight(player)) {
            return;
        }
        switch (Combat.get(player).stance()) {
            case SHEATHED -> PacketDistributor.sendToServer(new DrawRequest(true));
            case DRAWN -> PacketDistributor.sendToServer(new DrawRequest(false));
            default -> {}
        }
    }

    /** Same clock as the server, so stamina needs no packet while it refills. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            CombatState state = Combat.get(player);
            if (!Combat.isResting(state)) {
                Combat.store(player, CombatRules.tick(state));
            }
        }
        if (event.getEntity() instanceof AbstractClientPlayer player && Combat.get(player).stance() == Stance.DRAWN) {
            PlayerAnimations.holdGuard(player);
        }
    }

    /** {@link dev.traque.mixin.LocalPlayerMixin} prevents a new sprint, this ends the current one. */
    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        if (player.isSprinting() && !CombatRules.canSprint(Combat.get(player))) {
            player.setSprinting(false);
        }
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (event.isAttack() && player != null && !CombatRules.canUseItems(Combat.get(player))) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** The game zooms in on slowed players. Take our own slowdown out of that computation. */
    @SubscribeEvent
    static void onFov(ComputeFovModifierEvent event) {
        var player = event.getPlayer();
        var ours = player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Combat.SPEED_MODIFIER);
        float walking = player.getAbilities().getWalkingSpeed();
        if (ours == null || walking == 0) {
            return;
        }
        float ratio = (float) player.getAttributeValue(Attributes.MOVEMENT_SPEED) / walking;
        float without = ratio / (float) (1 + ours.amount());
        float raw = event.getFovModifier() * (without + 1) / (ratio + 1);
        float effect = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(Mth.lerp(effect, 1, raw));
    }
}
