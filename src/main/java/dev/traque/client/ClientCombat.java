package dev.traque.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.Swings;
import dev.traque.combat.rules.Attacks;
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
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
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
        boolean self = player instanceof LocalPlayer;
        // Older than the action being predicted: the answer to that action will carry the right state.
        if (player == null || self && ClientActions.isAwaitingAnswer()) {
            return;
        }
        CombatState state = message.state();
        if (Swings.isSwinging(state)) {
            Swings.face(player, message.yaw());
        }
        // An attack can follow the same attack, but our own was already started here.
        boolean again = !self && state.ticks() == 0 && state.stance() == Combat.get(player).stance();
        adopt(player, state);
        if (again) {
            PlayerAnimations.playFor(player, state.stance());
        }
    }

    static void adopt(AbstractClientPlayer player, CombatState state) {
        Stance before = Combat.get(player).stance();
        Combat.store(player, state);
        if (state.stance() != before) {
            PlayerAnimations.playFor(player, state.stance());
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
                CombatState next = CombatRules.tick(state);
                if (Attacks.isCharging(state) && !Attacks.isCharging(next)) {
                    ClientSwings.begin(player, next);
                } else {
                    Combat.store(player, next);
                }
            }
        } else if (event.getEntity() instanceof AbstractClientPlayer other && Attacks.isCharging(Combat.get(other))) {
            // The charge level of the others comes from its ticks. The server tells when it ends.
            CombatState next = CombatRules.tick(Combat.get(other));
            if (Attacks.isCharging(next)) {
                Combat.store(other, next);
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
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        float walking = player.getAbilities().getWalkingSpeed();
        if (!speed.hasModifier(Combat.SPEED_MODIFIER) || walking == 0) {
            return;
        }
        float ratio = (float) speed.getValue() / walking;
        float without = (float) speedWithoutOurs(speed) / walking;
        float raw = event.getFovModifier() * (without + 1) / (ratio + 1);
        float effect = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(Mth.lerp(effect, 1, raw));
    }

    /** Added up again from the start: our modifier can be a multiplication by zero, which cannot be undone. */
    private static double speedWithoutOurs(AttributeInstance speed) {
        double added = speed.getBaseValue(), scale = 1, factor = 1;
        for (var modifier : speed.getModifiers()) {
            if (!modifier.is(Combat.SPEED_MODIFIER)) {
                switch (modifier.operation()) {
                    case ADD_VALUE -> added += modifier.amount();
                    case ADD_MULTIPLIED_BASE -> scale += modifier.amount();
                    case ADD_MULTIPLIED_TOTAL -> factor *= 1 + modifier.amount();
                }
            }
        }
        return added * scale * factor;
    }
}
