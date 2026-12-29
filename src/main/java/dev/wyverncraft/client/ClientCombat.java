package dev.wyverncraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.net.DrawRequest;
import dev.wyverncraft.net.EquipmentChanged;
import dev.wyverncraft.net.GuardHit;
import dev.wyverncraft.net.StaminaChanged;
import dev.wyverncraft.net.StanceChanged;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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

/** The sheathe, guard and focus keys, the local copy of the state, and what the stance forbids. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientCombat {
    static final KeyMapping GUARD_KEY = new KeyMapping("key.wyverncraft.guard",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.wyverncraft");
    /** On the same key as the inventory: one works with the weapon out, the other with the weapon on the back. */
    static final KeyMapping SHEATHE_KEY = new KeyMapping("key.wyverncraft.sheathe",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, "key.categories.wyverncraft");

    /** Strikes the open wounds, with a weapon that knows how. */
    static final KeyMapping FOCUS_KEY = new KeyMapping("key.wyverncraft.focus",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.wyverncraft");

    private static final int LANDING_DUST = 26;

    private ClientCombat() {}

    /** Sheathe and the inventory never answer at the same time, so they do not conflict. */
    public static boolean shareOneKey(KeyMapping one, KeyMapping other) {
        KeyMapping inventory = Minecraft.getInstance().options.keyInventory;
        return one == SHEATHE_KEY && other == inventory || one == inventory && other == SHEATHE_KEY;
    }

    static boolean consumeAll(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }

    /** Whether the weapon hangs on the back, including during a roll or a fall that started that way. */
    static boolean isOnBack(AbstractClientPlayer player) {
        return !CombatRules.isWeaponOut(Combat.get(player));
    }

    static AbstractClientPlayer findPlayer(int id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(id) instanceof AbstractClientPlayer player ? player : null;
    }

    public static void onEquipmentChanged(EquipmentChanged message) {
        var player = findPlayer(message.playerId());
        if (player != null) {
            Equipment.of(player).set(message.place(), message.stack());
        }
    }

    public static void onStanceChanged(StanceChanged message) {
        var player = findPlayer(message.playerId());
        boolean self = player instanceof LocalPlayer;
        CombatState state = message.state();
        boolean thrown = state.stance() == Stance.DOWNED;
        // Older than the action being predicted: the answer to that action will carry the right state.
        // A fall stops everything: the server refuses all that is asked meanwhile.
        if (player == null || self && !thrown && ClientActions.isAwaitingAnswer()) {
            return;
        }
        if (Swings.isTurned(state)) {
            Swings.correct(player, message.yaw());
        }
        // The server closes the chests, but does not know about the player's own inventory.
        if (self && thrown && Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>) {
            player.closeContainer();
        }
        // An attack can follow the same attack, but our own was already started here.
        boolean again = (!self || thrown) && state.ticks() == 0 && state.isSameMove(Combat.get(player));
        adopt(player, state);
        if (again) {
            PlayerAnimations.playFor(player, state);
        }
    }

    public static void onStaminaChanged(StaminaChanged message) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            Combat.store(player, Combat.get(player).withStamina(message.stamina()));
        }
    }

    /** The stance stays the same here: what changed is the stamina, or the opening of a perfect guard. */
    public static void onGuardHit(GuardHit message) {
        var player = findPlayer(message.playerId());
        if (player == null) {
            return;
        }
        if (!(player instanceof LocalPlayer) || !ClientActions.isAwaitingAnswer()) {
            adopt(player, message.state());
        }
        if (Combat.get(player).stance() == Stance.GUARDING) {
            PlayerAnimations.guardHit(player);
        }
    }

    static void adopt(AbstractClientPlayer player, CombatState state) {
        CombatState before = Combat.get(player);
        Combat.store(player, state);
        if (player instanceof LocalPlayer && before.stance() == Stance.GUARDING && state.stance() == Stance.DRAWN) {
            ClientActions.guardBroken();
        }
        if (!state.isSameMove(before)) {
            PlayerAnimations.playFor(player, state);
        }
    }

    /** Before the game reads its own keys, so that the inventory does not open while the weapon is out. */
    @SubscribeEvent
    static void onBeforeTick(ClientTickEvent.Pre event) {
        ComboHelp.tick();
        boolean sheathe = consumeAll(SHEATHE_KEY);
        boolean guard = consumeAll(GUARD_KEY);
        boolean focus = consumeAll(FOCUS_KEY);
        var mc = Minecraft.getInstance();
        if (!sheathe && !guard && !focus || mc.player == null) {
            return;
        }
        if (guard && Combat.canFight(mc.player)) {
            var moves = WeaponFamilies.moves(Equipment.weapon(mc.player));
            if (moves.guards()) {
                ClientActions.pressGuard();
            } else if (moves.usesSpecial()) {
                ClientActions.want(CombatAction.SPECIAL);
            }
        }
        if (focus && ClientSwings.isWeaponOut(mc.player) && WeaponFamilies.moves(Equipment.weapon(mc.player)).usesFocus()) {
            ClientActions.want(CombatAction.FOCUS);
        }
        if (sheathe && !isOnBack(mc.player)) {
            ClientActions.want(CombatAction.SHEATHE);
            if (mc.options.keyInventory.getKey().equals(SHEATHE_KEY.getKey())) {
                consumeAll(mc.options.keyInventory);
            }
        }
    }

    static boolean tryDraw(LocalPlayer player) {
        if (!Combat.canFight(player)) {
            return false;
        }
        PacketDistributor.sendToServer(new DrawRequest(true));
        return true;
    }

    static boolean trySheathe(LocalPlayer player) {
        CombatState state = Combat.get(player);
        // The attack that just ended here may last a tick or two more on the server, which would refuse.
        if (state.stance() != Stance.DRAWN || state.ticks() < ClientActions.REST_TICKS) {
            return false;
        }
        PacketDistributor.sendToServer(new DrawRequest(false));
        return true;
    }

    /** Same clock as the server, so stamina needs no packet while it refills. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            Recovery.followTick(player);
            CombatState state = Combat.get(player);
            if (!Combat.isResting(state)) {
                CombatState next = Combat.next(player, state);
                if ((next.isCharging() || next.attack() != null) && !next.isSameMove(state)) {
                    ClientSwings.begin(player, next);
                } else if (state.stance() == Stance.DOWNED) {
                    adopt(player, next);
                } else {
                    Combat.store(player, next);
                }
            }
            Swings.steer(player, Combat.get(player));
            Skills.followTick(player);
        } else if (event.getEntity() instanceof AbstractClientPlayer other) {
            CombatState state = Combat.get(other);
            // The charge level and the fall of the others follow their ticks. The server tells when they end.
            if (state.isCharging() || state.stance() == Stance.DOWNED) {
                CombatState next = CombatRules.tick(state);
                if (next.isSameMove(state)) {
                    Combat.store(other, next);
                }
            }
        }
        if (event.getEntity() instanceof AbstractClientPlayer player) {
            CombatState state = Combat.get(player);
            PlayerAnimations.keepPace(player, state);
            if (state.stance() == Stance.DRAWN) {
                PlayerAnimations.holdGuard(player);
            } else if (state.stance() == Stance.DOWNED && state.ticks() == CombatRules.DOWNED_LANDS) {
                GroundDust.burst(player, player.getX(), player.getZ(), LANDING_DUST);
            }
        }
    }

    /** {@link dev.wyverncraft.mixin.LocalPlayerMixin} prevents a new sprint, this ends the current one. */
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
        // Neither hits nor mines while the weapon is out, nor while a click on the way to the server draws it.
        if (event.isAttack() && player != null && (!CombatRules.canUseItems(Combat.get(player)) || ClientActions.isDrawing())) {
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
